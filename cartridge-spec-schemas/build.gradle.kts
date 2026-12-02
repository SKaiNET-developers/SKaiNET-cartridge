// The released JSON Schemas of the cartridge spec as one Maven artifact, so a cartridge repository
// or a tool validates against the schema of a released spec version without copying files.
//
//   sk.ainet.cartridge:cartridge-spec-schemas:<spec version>.<patch>
//
// Resources only, no code. The schemas are taken from docs/modules/ROOT/examples (the one place
// they are edited) and packaged under sk/ainet/cartridge/spec/<spec version>/, for example
// sk/ainet/cartridge/spec/0.5/cartridge-descriptor.schema.json.
import groovy.json.JsonSlurper

plugins {
    `java-library`
    id("com.vanniktech.maven.publish") version "0.37.0"
}

val releaseVersion = providers.gradleProperty("VERSION_NAME").get()
// 0.5.0 -> 0.5: the spec version the schemas belong to; the third number counts artifact re-releases.
val specVersion = releaseVersion.split(".").take(2).joinToString(".")
val schemaDir = rootProject.layout.projectDirectory.dir("docs/modules/ROOT/examples")
val schemaFiles = listOf(
    "cartridge-descriptor.schema.json",
    "cartridge-manifest.schema.json",
    "cartridge-blueprint.schema.json",
    "materialization-profile.schema.json",
)

version = releaseVersion

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(21)) }
}

tasks.processResources {
    from(schemaDir) {
        include(schemaFiles)
        into("sk/ainet/cartridge/spec/$specVersion")
    }
    inputs.property("specVersion", specVersion)
}

// A release must carry the schemas of the spec version it is named after: every schema that has a
// spec_version enum has to accept that version, and none may accept a later one.
val verifySpecVersion = tasks.register("verifySpecVersion") {
    group = "verification"
    description = "Checks that the packaged schemas belong to the spec version of VERSION_NAME."
    val files = schemaFiles.map { schemaDir.file(it).asFile }
    val expected = specVersion
    inputs.files(files)
    inputs.property("specVersion", expected)
    doLast {
        fun key(v: String) = v.split(".").map { it.toInt() }.let { it[0] * 1000 + it[1] }
        files.forEach { file ->
            check(file.isFile) { "schema missing: $file" }
            val schema = JsonSlurper().parse(file) as Map<*, *>
            val properties = schema["properties"] as? Map<*, *> ?: return@forEach
            val versions = ((properties["spec_version"] as? Map<*, *>)?.get("enum") as? List<*>)
                ?.map { it.toString() } ?: return@forEach
            check(expected in versions) { "${file.name} does not accept spec_version $expected: $versions" }
            val newest = versions.maxBy { key(it) }
            check(newest == expected) {
                "${file.name} accepts spec_version $newest, newer than the release $releaseVersion"
            }
        }
    }
}

tasks.check { dependsOn(verifySpecVersion) }

mavenPublishing {
    coordinates(project.group.toString(), "cartridge-spec-schemas", releaseVersion)
    pom {
        name.set("SKaiNET cartridge spec schemas")
        description.set(
            "JSON Schemas of the SKaiNET cartridge spec $specVersion: descriptor, manifest, blueprint, " +
                "materialization profile",
        )
    }
}
