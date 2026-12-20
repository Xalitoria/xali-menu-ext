import mc.xalitoria.gradle.repo.mavenEssentialsX
import mc.xalitoria.gradle.repo.mavenPaperMC

// Extensions for EssentialsX: `essentials` (warps, homes, kits, back, afk) and `kits` (the kit list, preview and editor).
// The jar goes into plugins/XaliMenu/extensions. XaliMenu, the Paper API, the Kotlin runtime and EssentialsX are on the server,
// so none of them is in the jar.
repositories {
    mavenPaperMC()
    mavenEssentialsX()
}

dependencies {
    // XaliMenu's jar carries this API at run time.
    compileOnly(libs.xali.menu.api)
    compileOnly(libs.folia.api)
    // Its own dependencies include an older Paper API, which clashes with Folia's, so only its classes are used.
    compileOnly(libs.essentialsx) { isTransitive = false }
    compileOnly(libs.essentialsx.providers) { isTransitive = false }

    testImplementation(libs.xali.menu.api)
    testImplementation(libs.folia.api)
    testImplementation(libs.essentialsx) { isTransitive = false }
    testImplementation(libs.essentialsx.providers) { isTransitive = false }
}

tasks.test {
    useJUnitPlatform()
}
