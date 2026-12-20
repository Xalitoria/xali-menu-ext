package mc.xalitoria.menuext.essentials;

import com.earth2me.essentials.Kit;
import com.earth2me.essentials.Trade;
import com.earth2me.essentials.User;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.ess3.api.IEssentials;
import net.ess3.api.TranslatableException;
import net.ess3.api.events.AfkStatusChangeEvent;
import net.ess3.api.events.KitClaimEvent;
import net.ess3.api.events.UserTeleportHomeEvent;
import net.ess3.provider.SerializationProvider;
import net.essentialsx.api.v2.events.HomeModifyEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.xalitoria.menu.Action;
import net.xalitoria.menu.Catalog;
import net.xalitoria.menu.Condition;
import net.xalitoria.menu.ExtensionContext;
import net.xalitoria.menu.MenuContext;
import net.xalitoria.menu.MenuExtension;
import net.xalitoria.menu.Settings;
import net.xalitoria.menu.ValidatedItemProperty;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;

/**
 * An XaliMenu extension for EssentialsX, which knows nothing of XaliMenu and has no hook for it. It is one of the two extensions in
 * the jar of the {@code menu-ext/essentials} module, which goes into {@code plugins/XaliMenu/extensions}; it is not a plugin.
 *
 * <ul>
 *   <li>Catalogs: {@code essentials:warps}, {@code essentials:homes} and {@code essentials:kits}; every element has {@code name}, and warps and homes also
 *       {@code world}, {@code x}, {@code y}, {@code z}; kits {@code ready} and {@code wait} (seconds until the kit can be used again).</li>
 *   <li>Conditions: {@code essentials:state} ({@code is = afk|god|vanished|muted|jailed}), {@code essentials:home} (the viewer has a home, {@code name} for a
 *       given one) and {@code essentials:kit} (the viewer may use the kit now).</li>
 *   <li>Actions: {@code essentials:warp}, {@code essentials:home}, {@code essentials:sethome}, {@code essentials:delhome}, {@code essentials:kit}, {@code essentials:back}
 *       and {@code essentials:afk}. They go through EssentialsX's own rules (permissions, delays, fees, the home limit) and answer in its
 *       language, as its commands do.</li>
 *   <li>Item properties: {@code essentials:kit-preview} ({@code kit}, optional {@code prefix}), which appends the items of a kit to the stack's lore
 *       and validates static kit names.</li>
 * </ul>
 *
 * The class that is created by XaliMenu mentions nothing of EssentialsX: everything that does is in {@link Ess} and the classes
 * under it, which are only loaded once {@link #register} reaches them.
 */
public final class EssentialsExtension extends MenuExtension {
    @Override
    public String getIdentifier() {
        return "essentials";
    }

    @Override
    public String getAuthor() {
        return "Xalitoria";
    }

    @Override
    public String getVersion() {
        return "1.1.0";
    }

    @Override
    public List<String> getRequiredPlugins() {
        return List.of("Essentials");
    }

    @Override
    public void register(ExtensionContext context) {
        Ess.register(context);
    }

    /** What touches EssentialsX. */
    static final class Ess {
        private Ess() {}

        static void register(ExtensionContext context) {
            context.registerCatalog("warps", Map.of("name", "spawn", "world", "world", "x", "0", "y", "64", "z", "0"),
                Map.of("usable", "true"), settings -> new Warps(settings.getBoolean("usable", true)));
            context.registerCatalog("homes", Map.of("name", "home", "world", "world", "x", "0", "y", "64", "z", "0"), settings -> new Homes());
            context.registerCatalog("kits", Map.of("name", "tools", "ready", "true", "wait", "0"),
                Map.of("usable", "true"), settings -> new Kits(settings.getBoolean("usable", true)));

            context.registerCondition("state", settings -> new State(settings.requireString("is")));
            context.registerCondition("home", settings -> new HasHome(settings.getString("name")));
            context.registerCondition("kit", settings -> new KitReady(settings.requireString("name")));

            context.registerAction("warp", settings -> new Warp(settings.requireString("name")));
            context.registerAction("home", settings -> new Home(settings.getString("name", "home")));
            context.registerAction("sethome", settings -> new SetHome(settings.getString("name", "home")));
            context.registerAction("delhome", settings -> new DelHome(settings.getString("name", "home")));
            context.registerAction("kit", settings -> new GiveKit(settings.requireString("name")));
            context.registerAction("back", settings -> new Back());
            context.registerAction("afk", settings -> new Afk());

            context.registerItemProperty("kit-preview", Map.of("kit", "tools", "prefix", "&7- "),
                settings -> new KitPreview(settings.requireString("kit"), settings.getString("prefix", "&7- ")));

            ShippedMenus.install(context, "essentials", ShippedMenus.ESSENTIALS);
        }

        static IEssentials essentials() {
            var plugin = Bukkit.getPluginManager().getPlugin("Essentials");
            return plugin instanceof IEssentials ess ? ess : null;
        }

        static User user(MenuContext ctx) {
            IEssentials ess = essentials();
            return ess == null ? null : ess.getUser(ctx.getPlayer());
        }

        /** Says what went wrong in EssentialsX's own words, the way its commands do. */
        static void fail(User user, Throwable error) {
            Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
            if (cause instanceof TranslatableException translatable) {
                user.sendTl(translatable.getTlKey(), translatable.getArgs());
            } else {
                IEssentials ess = essentials();
                if (ess != null) ess.showError(user.getSource(), cause, "xalimenu");
            }
        }

        /** Runs [body] for an action that needs the permission; a denial and a failure are answered as EssentialsX would and abort the action chain. */
        static void run(MenuContext ctx, String permission, Body body) {
            if (!ctx.getPlayer().isOnline() || ctx.getPlayer().isDead()) {
                ctx.abort();
                return;
            }
            User user = user(ctx);
            if (user == null) {
                ctx.abort();
                return;
            }
            if (user.isJailed() && !"afk".equals(permission)) {
                user.sendTl("jailMessage");
                ctx.abort();
                return;
            }
            if (!user.isAuthorized("essentials." + permission)) {
                user.sendTl("noAccessCommand");
                ctx.abort();
                return;
            }
            try {
                body.run(user);
            } catch (Exception error) {
                fail(user, error);
                ctx.abort();
            }
        }

        /** The result of an asynchronous teleport: it answers a failure, and a success is told by EssentialsX itself. */
        static CompletableFuture<Boolean> teleportResult(User user) {
            return teleportResult(user, null);
        }

        /** The same, and when it worked [key] (with [args]) is said, which a command of EssentialsX says itself and the teleport does not. */
        static CompletableFuture<Boolean> teleportResult(User user, String key, Object... args) {
            CompletableFuture<Boolean> future = new CompletableFuture<>();
            future.whenComplete((done, error) -> {
                if (error != null) {
                    fail(user, error);
                } else if (Boolean.TRUE.equals(done) && key != null) {
                    user.sendTl(key, args);
                }
            });
            return future;
        }

        static boolean perWarp(User user, String warp, boolean usable) {
            IEssentials ess = essentials();
            return ess != null && (!usable || !ess.getSettings().getPerWarpPermission() || user.isAuthorized("essentials.warps." + warp.toLowerCase(Locale.ROOT)));
        }

        static boolean worldPermitted(User user, Location target, boolean settingEnabled) {
            if (!settingEnabled || target == null) return true;
            World toWorld = target.getWorld();
            if (toWorld == null || toWorld.equals(user.getBase().getWorld())) return true;
            String perm = "essentials.worlds." + toWorld.getName();
            if (!user.isAuthorized(perm)) {
                user.sendTl("noPerm", perm);
                return false;
            }
            return true;
        }

        static Map<String, String> place(String name, Location location) {
            Map<String, String> values = new LinkedHashMap<>();
            values.put("name", name);
            values.put("world", location.getWorld() == null ? "" : location.getWorld().getName());
            values.put("x", String.valueOf(location.getBlockX()));
            values.put("y", String.valueOf(location.getBlockY()));
            values.put("z", String.valueOf(location.getBlockZ()));
            return values;
        }

        /**
         * Whether the viewer may use the kit. The checks of {@link Kit} itself (checkPerms, checkDelay) tell the player why they fail, which
         * a catalog or a condition asked on every refresh must not do, so these read the same facts without saying anything.
         */
        static boolean permitted(Kit kit, User user) {
            return user.isAuthorized("essentials.kits." + kit.getName().toLowerCase(Locale.ROOT));
        }

        /** Whether the kit can be used now: it has never been used, or its delay is over. A kit that is once only and used is not. */
        static boolean ready(Kit kit, User user) {
            try {
                return kit.getNextUse(user) == 0;
            } catch (Exception unknown) {
                return false;
            }
        }

        /** Seconds until the kit can be used again from a pre-fetched [nextUse] timestamp; 0 when it can, or never can. */
        static long waitingFrom(long nextUse) {
            return nextUse <= 0 ? 0 : Math.max(0, (nextUse - System.currentTimeMillis() + 999) / 1000);
        }

        /** Seconds until the kit can be used again; 0 when it can, or never can. */
        static long waiting(Kit kit, User user) {
            try {
                return waitingFrom(kit.getNextUse(user));
            } catch (Exception unknown) {
                return 0;
            }
        }

        @FunctionalInterface
        interface Body {
            void run(User user) throws Exception;
        }
    }

    // Catalogs.

    private record Warps(boolean usable) implements Catalog {
        @Override
        public List<Map<String, String>> elements(MenuContext ctx) {
            IEssentials ess = Ess.essentials();
            User user = Ess.user(ctx);
            if (ess == null || user == null) return List.of();
            List<Map<String, String>> elements = new ArrayList<>();
            for (String name : new TreeSet<>(ess.getWarps().getList())) {
                if (!Ess.perWarp(user, name, usable)) continue;
                try {
                    elements.add(Ess.place(name, ess.getWarps().getWarp(name)));
                } catch (Exception ignored) {
                    // a warp in a world that is not loaded has no place to show
                }
            }
            return elements;
        }
    }

    private record Homes() implements Catalog {
        @Override
        public List<Map<String, String>> elements(MenuContext ctx) {
            User user = Ess.user(ctx);
            if (user == null) return List.of();
            List<Map<String, String>> elements = new ArrayList<>();
            for (String name : new TreeSet<>(user.getHomes())) {
                try {
                    elements.add(Ess.place(name, user.getHome(name)));
                } catch (Exception ignored) {
                    // a home in a world that is not loaded
                }
            }
            return elements;
        }
    }

    private record Kits(boolean usable) implements Catalog {
        @Override
        public List<Map<String, String>> elements(MenuContext ctx) {
            IEssentials ess = Ess.essentials();
            User user = Ess.user(ctx);
            if (ess == null || user == null) return List.of();
            if (!user.isAuthorized("essentials.kit")) return List.of();
            List<Map<String, String>> elements = new ArrayList<>();
            for (String name : new TreeSet<>(ess.getKits().getKitKeys())) {
                try {
                    Kit kit = new Kit(name, ess);
                    boolean allowed = Ess.permitted(kit, user);
                    if (usable && !allowed) continue;
                    long nextUse;
                    try {
                        nextUse = kit.getNextUse(user);
                    } catch (Exception unknown) {
                        nextUse = -1;
                    }
                    Map<String, String> values = new LinkedHashMap<>();
                    values.put("name", name);
                    values.put("ready", String.valueOf(allowed && nextUse == 0));
                    values.put("wait", String.valueOf(Ess.waitingFrom(nextUse)));
                    elements.add(values);
                } catch (Exception ignored) {
                    // a kit that is not well defined is left out, as /kits does
                }
            }
            return elements;
        }
    }

    // Conditions.

    private record State(String what) implements Condition {
        State {
            if (!List.of("afk", "god", "vanished", "muted", "jailed").contains(what)) {
                throw new IllegalArgumentException("'is' must be afk, god, vanished, muted or jailed, not '" + what + "'");
            }
        }

        @Override
        public boolean test(MenuContext ctx) {
            User user = Ess.user(ctx);
            if (user == null) return false;
            return switch (what) {
                case "afk" -> user.isAfk();
                case "god" -> user.isGodModeEnabled();
                case "vanished" -> user.isVanished();
                case "muted" -> user.isMuted();
                default -> user.isJailed();
            };
        }
    }

    private record HasHome(String name) implements Condition {
        @Override
        public boolean test(MenuContext ctx) {
            User user = Ess.user(ctx);
            if (user == null) return false;
            List<String> homes = user.getHomes();
            if (name == null) return !homes.isEmpty();
            String resolved = ctx.parse(name).trim();
            return !resolved.isEmpty() && homes.stream().anyMatch(home -> home.equalsIgnoreCase(resolved));
        }
    }

    private record KitReady(String name) implements Condition {
        @Override
        public boolean test(MenuContext ctx) {
            IEssentials ess = Ess.essentials();
            User user = Ess.user(ctx);
            if (ess == null || user == null) return false;
            try {
                String resolved = ctx.parse(name).trim();
                if (resolved.isEmpty()) return false;
                String match = ess.getKits().matchKit(resolved);
                if (match == null) return false;
                Kit kit = new Kit(match, ess);
                return user.isAuthorized("essentials.kit") && Ess.permitted(kit, user) && Ess.ready(kit, user);
            } catch (Exception missing) {
                return false;
            }
        }
    }

    // Actions.

    private record Warp(String name) implements Action {
        @Override
        public void run(MenuContext ctx) {
            Ess.run(ctx, "warp", user -> {
                String warpName = ctx.parse(this.name);
                IEssentials ess = Ess.essentials();
                if (!Ess.perWarp(user, warpName, true)) {
                    user.sendTl("noPerm", "essentials.warps." + warpName.toLowerCase(Locale.ROOT));
                    ctx.abort();
                    return;
                }
                Location target = ess.getWarps().getWarp(warpName);
                if (!Ess.worldPermitted(user, target, ess.getSettings().isWorldTeleportPermissions())) {
                    ctx.abort();
                    return;
                }
                Trade commandTrade = new Trade("warp", ess);
                Trade warpTrade = new Trade("warp-" + warpName.toLowerCase(Locale.ROOT), ess);
                BigDecimal total = BigDecimal.ZERO;
                BigDecimal warpCost = warpTrade.getCommandCost(user);
                if (warpCost != null) total = total.add(warpCost);
                BigDecimal cmdCost = commandTrade.getCommandCost(user);
                if (cmdCost != null) total = total.add(cmdCost);
                Trade trade = total.compareTo(BigDecimal.ZERO) > 0 ? new Trade(total, ess) : commandTrade;
                user.getAsyncTeleport().warp(user, warpName, trade, PlayerTeleportEvent.TeleportCause.COMMAND, Ess.teleportResult(user));
            });
        }
    }

    private record Home(String name) implements Action {
        @Override
        public void run(MenuContext ctx) {
            Ess.run(ctx, "home", user -> {
                String homeName = ctx.parse(this.name);
                Location location = user.getHome(homeName);
                if (location == null) {
                    user.sendTl("invalidHome", homeName);
                    ctx.abort();
                    return;
                }
                IEssentials ess = Ess.essentials();
                if (!Ess.worldPermitted(user, location, ess.getSettings().isWorldHomePermissions())) {
                    ctx.abort();
                    return;
                }
                UserTeleportHomeEvent homeEvent = new UserTeleportHomeEvent(
                    user, homeName, location, UserTeleportHomeEvent.HomeType.HOME);
                Bukkit.getPluginManager().callEvent(homeEvent);
                if (homeEvent.isCancelled()) {
                    ctx.abort();
                    return;
                }
                user.getAsyncTeleport().teleport(location, new Trade("home", ess), PlayerTeleportEvent.TeleportCause.COMMAND,
                    Ess.teleportResult(user, "teleportHome", homeName));
            });
        }
    }

    private record SetHome(String name) implements Action {
        @Override
        public void run(MenuContext ctx) {
            Ess.run(ctx, "sethome", user -> {
                String name = ctx.parse(this.name);
                if ("bed".equalsIgnoreCase(name) || !name.matches("[A-Za-z0-9_-]+")) {
                    user.sendTl("invalidHomeName");
                    ctx.abort();
                    return;
                }
                IEssentials ess = Ess.essentials();
                boolean known = user.getHomes().stream().anyMatch(home -> home.equalsIgnoreCase(name));
                if (!known && !user.getHomes().isEmpty() && !user.isAuthorized("essentials.sethome.multiple")) {
                    user.sendTl("maxHomes", 1);
                    ctx.abort();
                    return;
                }
                int limit = ess.getSettings().getHomeLimit(user);
                if (!known && user.getHomes().size() >= limit && !user.isAuthorized("essentials.sethome.multiple.unlimited")) {
                    user.sendTl("maxHomes", limit);
                    ctx.abort();
                    return;
                }
                Location newLocation = user.getBase().getLocation();
                HomeModifyEvent modifyEvent = known
                    ? new HomeModifyEvent(user, user, user.getHome(name), newLocation, name, name, HomeModifyEvent.HomeModifyCause.UPDATE)
                    : new HomeModifyEvent(user, user, null, newLocation, null, name, HomeModifyEvent.HomeModifyCause.CREATE);
                Bukkit.getPluginManager().callEvent(modifyEvent);
                if (modifyEvent.isCancelled()) {
                    ctx.abort();
                    return;
                }
                Trade trade = new Trade("sethome", ess);
                trade.isAffordableFor(user);
                trade.charge(user);
                user.setHome(name, newLocation);
                user.sendTl("homeSet");
            });
        }
    }

    private record DelHome(String name) implements Action {
        @Override
        public void run(MenuContext ctx) {
            Ess.run(ctx, "delhome", user -> {
                String name = ctx.parse(this.name);
                HomeModifyEvent modifyEvent = new HomeModifyEvent(
                    user, user, user.getHome(name), null, name, null, HomeModifyEvent.HomeModifyCause.DELETE);
                Bukkit.getPluginManager().callEvent(modifyEvent);
                if (modifyEvent.isCancelled()) {
                    ctx.abort();
                    return;
                }
                user.delHome(name);
                user.sendTl("deleteHome", name);
            });
        }
    }

    private record GiveKit(String name) implements Action {
        @Override
        public void run(MenuContext ctx) {
            Ess.run(ctx, "kit", user -> {
                IEssentials ess = Ess.essentials();
                String match = ess.getKits().matchKit(ctx.parse(name));
                if (match == null) {
                    user.sendTl("kitNotFound");
                    ctx.abort();
                    return;
                }
                // Follow EssentialsX's /kit checks and fire KitClaimEvent; charge before setTime so a charge failure never burns cooldowns.
                Kit kit = new Kit(match, ess);
                kit.checkPerms(user);
                kit.checkDelay(user);
                kit.checkAffordable(user);
                KitClaimEvent claimEvent = new KitClaimEvent(user, kit);
                Bukkit.getPluginManager().callEvent(claimEvent);
                if (claimEvent.isCancelled()) {
                    ctx.abort();
                    return;
                }
                kit.chargeUser(user);
                kit.setTime(user);
                boolean fits = kit.expandItems(user);
                user.sendTl("kitReceive", match);
                if (!fits) user.sendTl("kitInvFull");
            });
        }
    }

    private record Back() implements Action {
        @Override
        public void run(MenuContext ctx) {
            Ess.run(ctx, "back", user -> {
                IEssentials ess = Ess.essentials();
                Location last = user.getLastLocation();
                if (last != null && last.getWorld() != null) {
                    if (!Ess.worldPermitted(user, last, ess.getSettings().isWorldTeleportPermissions())) {
                        ctx.abort();
                        return;
                    }
                    String backPerm = "essentials.back.into." + last.getWorld().getName();
                    if (!user.isAuthorized(backPerm)) {
                        user.sendTl("noPerm", backPerm);
                        ctx.abort();
                        return;
                    }
                }
                user.getAsyncTeleport().back(new Trade("back", ess), Ess.teleportResult(user));
            });
        }
    }

    private record Afk() implements Action {
        @Override
        public void run(MenuContext ctx) {
            Ess.run(ctx, "afk", user -> user.setAfk(!user.isAfk(), AfkStatusChangeEvent.Cause.COMMAND));
        }
    }

    // Item properties.

    private record PreviewEntry(String material, String amount) {}

    private record CachedPreview(List<String> rawSnapshot, String currency, List<PreviewEntry> entries) {}

    private record KitPreview(String kit, String prefix) implements ValidatedItemProperty {
        private static final Pattern WHITESPACE = Pattern.compile("\\s+");
        private static final ConcurrentHashMap<String, CachedPreview> PREVIEW_CACHE = new ConcurrentHashMap<>();

        @Override
        public List<String> validate() {
            if (kit.contains("{") || kit.contains("%")) return List.of();
            IEssentials ess = Ess.essentials();
            if (ess != null && ess.getKits().matchKit(kit) == null) {
                return List.of("kit '" + kit + "' does not exist");
            }
            return List.of();
        }

        private static List<PreviewEntry> previewEntries(IEssentials ess, String match) {
            List<String> raw;
            try {
                raw = new Kit(match, ess).getItems();
            } catch (Exception ignored) {
                return List.of();
            }
            if (raw == null || raw.isEmpty()) {
                PREVIEW_CACHE.remove(match);
                return List.of();
            }
            String currency = ess.getSettings().getCurrencySymbol();
            if (currency == null || currency.isEmpty()) currency = "$";
            CachedPreview cached = PREVIEW_CACHE.get(match);
            if (cached != null && cached.currency().equals(currency) && cached.rawSnapshot().equals(raw)) {
                return cached.entries();
            }
            SerializationProvider serializer = ess.provider(SerializationProvider.class);
            List<PreviewEntry> parsed = new ArrayList<>();
            for (String line : raw) {
                String trimmed = line == null ? "" : line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("/") || trimmed.startsWith("$") || trimmed.startsWith(currency)) continue;
                if (trimmed.startsWith("slot:")) {
                    int space = trimmed.indexOf(' ');
                    if (space == -1) continue;
                    trimmed = trimmed.substring(space + 1).trim();
                }
                String material;
                String amount;
                if (trimmed.startsWith("@")) {
                    if (serializer == null) continue;
                    try {
                        ItemStack stack = serializer.deserializeItem(Base64.getMimeDecoder().decode(trimmed.substring(1)));
                        if (stack == null || stack.getType().isAir()) continue;
                        material = stack.getType().getKey().getKey();
                        amount = String.valueOf(Math.max(1, stack.getAmount()));
                    } catch (Exception ignored) {
                        continue;
                    }
                } else {
                    String[] parts = WHITESPACE.split(trimmed);
                    if (parts.length == 0 || parts[0].isEmpty()) continue;
                    int colon = parts[0].indexOf(':');
                    material = colon >= 0 ? parts[0].substring(0, colon) : parts[0];
                    amount = parts.length > 1 ? parts[1] : "1";
                }
                parsed.add(new PreviewEntry(material, amount));
            }
            if (PREVIEW_CACHE.size() > 256 && !PREVIEW_CACHE.containsKey(match)) PREVIEW_CACHE.clear();
            PREVIEW_CACHE.put(match, new CachedPreview(List.copyOf(raw), currency, List.copyOf(parsed)));
            return parsed;
        }

        @Override
        public void apply(ItemStack item, MenuContext ctx) {
            IEssentials ess = Ess.essentials();
            if (ess == null) return;
            String resolved = ctx.parse(kit).trim();
            if (resolved.isEmpty()) return;
            String match = ess.getKits().matchKit(resolved);
            if (match == null) return;
            User user = Ess.user(ctx);
            if (user == null || !user.isAuthorized("essentials.kits." + match.toLowerCase(Locale.ROOT))) return;
            List<PreviewEntry> entries = previewEntries(ess, match);
            if (entries.isEmpty()) return;
            List<Component> extra = new ArrayList<>(entries.size());
            for (PreviewEntry entry : entries) {
                extra.add(ctx.component(prefix + entry.material() + " x" + entry.amount())
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            }
            item.editMeta(meta -> {
                List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
                lore.addAll(extra);
                meta.lore(lore);
            });
        }
    }
}
