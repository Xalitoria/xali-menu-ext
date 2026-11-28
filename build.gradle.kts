plugins {
    kotlin("jvm")
    id("mc.xalitoria.conventions")
}

// Extensions for XaliMenu, for plugins that have no XaliMenu support of their own. Each submodule is one jar for
// `plugins/XaliMenu/extensions`, not a plugin: nothing here has a plugin descriptor, and nothing is shaded.
subprojects {
    // Named for the package of what the module holds, see the Packages section of the root README.
    group = "mc.xalitoria.menuext"
    version = "0.1.0"
}

tasks.named("build") {
    dependsOn(subprojects.map { "${it.path}:build" })
}
