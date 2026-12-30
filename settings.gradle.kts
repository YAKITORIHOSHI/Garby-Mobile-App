pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Garby"
include(":app")

// Keep generated outputs off a network share when local.properties opts in. Automatic mode
// gives each checkout its own folder under LOCALAPPDATA or the Gradle user home.
val buildRootSetting = rootDir.resolve("local.properties")
    .takeIf { it.isFile }
    ?.let { file -> java.util.Properties().apply { file.inputStream().use { load(it) } } }
    ?.getProperty("garby.buildRoot")
    ?.trim()

val garbyBuildRoot = when (buildRootSetting) {
    null, "" -> null
    "auto" -> {
        val localAppData = providers.environmentVariable("LOCALAPPDATA").orNull
            ?.let(::File)
            ?.takeIf { it.isAbsolute }
        (localAppData ?: gradle.gradleUserHomeDir)
            .resolve("garby-gradle-build")
            .resolve(Integer.toHexString(rootDir.absolutePath.hashCode()))
    }
    else -> File(buildRootSetting).takeIf { it.isAbsolute }
}

if (garbyBuildRoot != null) {
    gradle.beforeProject {
        val name = if (path == ":") "root" else path.removePrefix(":").replace(':', '_')
        layout.buildDirectory.set(garbyBuildRoot.resolve(name))
    }
}
