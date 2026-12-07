plugins {
	id("com.modrinth.minotaur") version "2+"
	id("me.modmuss50.mod-publish-plugin") version "1.0.+"
	id("fabric-loom") version "1.19+"
	id("maven-publish")
	id("java")
}

fun env(key: String): String = providers.environmentVariable(key).orElse("").get()
fun present(key: String): Boolean = providers.environmentVariable(key).isPresent
fun prop(key: String): String = property(key)!!.toString()

val buildNum = env("GITHUB_RUN_NUMBER")
	.takeIf { it.isNotBlank() }
	?.let { "build.$it" }
	?: "local"

version = "${prop("mod.version")}+mc${prop("env.minecraft")}"
base.archivesName = prop("mod.archives_base_name")
group = prop("mod.maven_group")


repositories {
	mavenCentral()
	mavenLocal()

	fun strictMaven(url: String, alias: String, vararg groups: String) = exclusiveContent {
		forRepository { maven(url) { name = alias } }
		filter { groups.forEach(::includeGroup) }
	}

	strictMaven("https://maven.ladysnake.org/releases", "Ladysnake [CCA, Ratatouille]")
	strictMaven("https://maven.wispforest.io/releases/", "WispForest [OwO]")
	strictMaven("https://maven.blamejared.com/", "BlameJared [Veil]")
	strictMaven("https://maven.ryanhcode.dev/releases", "RyanHCode [ImGuiMC]")
	strictMaven("https://maven.terraformersmc.com/", "Terraformers [Mod Menu]")
	strictMaven("https://api.modrinth.com/maven", "Modrinth [Sodium, Iris, Wathe]")
	strictMaven("https://maven.maxhenkel.de/releases", "Max Henkel [Voice Chat]")
	strictMaven("https://maven.maxhenkel.de/repository/public", "Max Henkel But Different [Voice Chat]")
	strictMaven("https://maven.uuid.gg/releases", "Datasync [Wathe/Ratatouille]")
	strictMaven("https://maven.bawnorton.com/releases", "Bawnorton [Mixin^2]")
}

loom {
	runs {
		named("client") {
			jvmArguments.add("--enable-native-access=ALL-UNNAMED")
		}
	}
	accessWidenerPath = file("src/main/resources/tailwind.accesswidener")
}

dependencies {
	minecraft("com.mojang:minecraft:${prop("env.minecraft")}")
	mappings("net.fabricmc:yarn:${prop("env.yarn")}:v2")
	modImplementation("net.fabricmc:fabric-loader:${prop("env.loader")}")
	modImplementation("net.fabricmc.fabric-api:fabric-api:${prop("deps.fapi")}")

	modApi("maven.modrinth:wathe:${prop("deps.wathe")}")
	modImplementation("dev.doctor4t:ratatouille:${prop("deps.ratatouille")}")
	modImplementation("org.ladysnake.cardinal-components-api:cardinal-components-api:${prop("deps.cca")}")

	annotationProcessor("io.wispforest:owo-lib:${prop("deps.owo")}")
	modImplementation("io.wispforest:owo-lib:${prop("deps.owo")}")
	include("io.wispforest:owo-sentinel:${prop("deps.owo")}")

	implementation("com.github.bawnorton.mixinsquared:mixinsquared-fabric:0.3.9")
	include("com.github.bawnorton.mixinsquared:mixinsquared-fabric:0.3.9")

	modCompileOnly("maven.modrinth:sodium:${prop("deps.sodium")}")
	modLocalRuntime("maven.modrinth:sodium:${prop("deps.sodium")}")
	modCompileOnly("maven.modrinth:iris:${prop("deps.iris")}")
	modLocalRuntime("maven.modrinth:iris:${prop("deps.iris")}")
	modLocalRuntime("maven.modrinth:midnightlib:${prop("r.deps.midnightlib")}")
	modLocalRuntime("maven.modrinth:simple-voice-chat:fabric-${prop("env.minecraft")}-${prop("r.deps.voicechat")}")
	modLocalRuntime("com.terraformersmc:modmenu:${prop("r.deps.mod_menu")}")
}

val targetJavaVersion = 21

java {
	toolchain.languageVersion = JavaLanguageVersion.of(targetJavaVersion)
	withSourcesJar()
}

tasks {
	withType<JavaCompile>().configureEach {
		options.encoding = "UTF-8"
		options.release = targetJavaVersion
	}

	processResources {
		duplicatesStrategy = DuplicatesStrategy.INCLUDE
		val props = mapOf(
			"version" to prop("mod.version"),
			"minecraft" to prop("env.minecraft"),
			"loader" to prop("env.loader"),
			"wathe" to prop("deps.wathe"),
			"owo" to prop("deps.owo")
		)
		props.forEach { (k, v) -> inputs.property(k, v) }
		filesMatching("fabric.mod.json") { expand(props) }
	}

	remapJar {
		archiveFileName.set("${prop("mod.archives_base_name")}-${prop("mod.version")}+$buildNum-mc${prop("env.minecraft")}.jar")
	}
}

val changelogText = rootProject.file("CHANGELOG.md").readText()
val regex = Regex("""## \[\d+(?:\.\d+)*\] - \d{4}-\d{2}-\d{2}[\s\S]*?(?=\n## \[|$)""")
val latestChange = regex.find(changelogText)?.value ?: "No changelog available"

publishMods {
	file = tasks.remapJar.flatMap { it.archiveFile }
	displayName = "Tailwind ${prop("mod.version")}"
	version = "${prop("mod.version")}-$buildNum+mc${prop("env.minecraft")}"
	changelog = latestChange
	type = when (val release = prop("mod.release").lowercase()) {
		"stable" -> STABLE
		"beta" -> BETA
		"alpha" -> ALPHA
		else -> error("Invalid mod.release: $release")
	}
	modLoaders.add("fabric")
	dryRun = env("GITHUB_ACTIONS") != "true"

	modrinth {
		version = "${prop("mod.version")}+mc${prop("env.minecraft")}"
		projectId = prop("publish.modrinth")
		accessToken = env("MODRINTH_TOKEN")
		minecraftVersions.add("1.21.1")

		requires {
			slug = "fabric-api"
		}

		requires {
			slug = "wathe"
		}

		optional {
			slug = "sodium"
		}

		optional {
			slug = "iris"
		}
	}

	github {
		repository = env("GITHUB_REPOSITORY")
		accessToken = env("GITHUB_TOKEN")
		commitish = env("GITHUB_SHA")
		tagName = "v${prop("mod.version")}"
	}
}

modrinth {
	syncBodyFrom = rootProject.file("README.md").readText()
	token = env("MODRINTH_TOKEN")
	projectId = prop("publish.modrinth")
}