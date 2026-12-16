dependencies {
    implementation(libs.fabric.loader)
    implementation(libs.fabric.api)
    implementation(libs.fabric.architectury)

    compileOnly(libs.fabric.energy.get().toString()) {
        exclude(group = "net.fabricmc.fabric-api")
    }

    compileOnly(project(path = ":common"))
}
