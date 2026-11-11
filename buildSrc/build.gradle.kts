plugins {
    `kotlin-dsl`
}

// Turns a version-catalog plugin alias into the Maven coordinates of its plugin marker,
// so convention plugins can apply it by id without repeating the version.
fun pluginMarker(plugin: Provider<PluginDependency>): Provider<String> =
    plugin.map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}" }

dependencies {
    implementation(pluginMarker(libs.plugins.kotlin.jvm))
    implementation(pluginMarker(libs.plugins.kotlin.spring))
    implementation(pluginMarker(libs.plugins.allure.adapter))
    implementation(pluginMarker(libs.plugins.allure.report))
    implementation(pluginMarker(libs.plugins.ktlint))
}
