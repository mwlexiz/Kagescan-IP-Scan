import org.gradle.internal.os.OperatingSystem

plugins {
    java
    application
}

group = "com.pulseip"
version = "1.0.0"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

repositories {
    mavenCentral()
}

val swtVersion = "3.128.0"

val swtPlatform: String by lazy {
    val os = OperatingSystem.current()
    val arch = System.getProperty("os.arch").lowercase()
    val isArm64 = arch.contains("aarch64") || arch.contains("arm64")
    when {
        os.isWindows -> if (isArm64) "win32.win32.aarch64" else "win32.win32.x86_64"
        os.isMacOsX -> if (isArm64) "cocoa.macosx.aarch64" else "cocoa.macosx.x86_64"
        os.isLinux -> if (isArm64) "gtk.linux.aarch64" else "gtk.linux.x86_64"
        else -> throw GradleException("Unsupported OS for SWT: ${os.name} ($arch)")
    }
}

val resolvedSwtPlatform = (findProperty("targetSwtPlatform") as String?) ?: swtPlatform

configurations.all {
    exclude(group = "org.eclipse.platform", module = "org.eclipse.swt.\${osgi.platform}")
}

dependencies {
    implementation("org.eclipse.platform:org.eclipse.swt.$resolvedSwtPlatform:$swtVersion")
    implementation("com.google.code.gson:gson:2.11.0")

    testImplementation(platform("org.junit:junit-bom:5.11.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass.set("com.pulseip.PulseIpScannerApp")
    if (OperatingSystem.current().isMacOsX) {
        applicationDefaultJvmArgs = listOf("-XstartOnFirstThread")
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
        showStandardStreams = true
    }
}

tasks.register<Jar>("fatJar") {
    group = "distribution"
    description = "Builds a runnable fat JAR including SWT and all dependencies for the current platform."
    archiveBaseName.set("kagescan-ip-scan")
    archiveClassifier.set(resolvedSwtPlatform)
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest {
        attributes["Main-Class"] = application.mainClass.get()
    }
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.endsWith(".jar") }
            .map { zipTree(it) }
    }) {
        exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
    }
}

tasks.register<Exec>("packageWindowsApp") {
    group = "distribution"
    description = "Packages a standalone Windows desktop application (app-image with native .exe launcher) using jpackage."
    dependsOn("fatJar")

    val distDir = layout.buildDirectory.dir("jpackage-input").get().asFile
    val outputDir = layout.buildDirectory.dir("dist").get().asFile
    val fatJarTask = tasks.named<Jar>("fatJar").get()

    doFirst {
        if (!OperatingSystem.current().isWindows) {
            throw GradleException("packageWindowsApp must be run on Windows.")
        }
        distDir.deleteRecursively()
        distDir.mkdirs()
        outputDir.deleteRecursively()
        outputDir.mkdirs()
        fatJarTask.archiveFile.get().asFile.copyTo(
            File(distDir, fatJarTask.archiveFileName.get()),
            overwrite = true
        )
    }

    val javaHome = System.getProperty("java.home")
    val jpackageExe = File(javaHome, "bin/jpackage.exe").absolutePath
    val iconFile = file("src/main/resources/icons/kagescan.ico")

    commandLine(
        jpackageExe,
        "--type", "app-image",
        "--name", "KagescanIPScan",
        "--app-version", project.version.toString(),
        "--vendor", "Kagescan",
        "--description", "Kagescan IP Scan - Fast multithreaded desktop IP, port and network topology scanner",
        "--icon", iconFile.absolutePath,
        "--input", distDir.absolutePath,
        "--main-jar", fatJarTask.archiveFileName.get(),
        "--main-class", application.mainClass.get(),
        "--dest", outputDir.absolutePath
    )
}
