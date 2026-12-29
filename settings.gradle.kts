pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "Repost-tiktok"
include(":app", ":overlay", ":url-validator")
project(":url-validator").projectDir = file("modules/url-validator")
