// The released JSON Schemas of the cartridge spec as one Maven artifact, so a cartridge repository
// or a tool validates against the schema of a released spec version without copying files.
//
//   sk.ainet.cartridge:cartridge-spec-schemas:<spec version>.<patch>
//
// Resources only, no code (the tests check the schemas against the examples and the KPI profiles). The schemas are taken from docs/modules/ROOT/examples (the one place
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
    "kpi-profile.schema.json",
)
// The KPI profiles of the task profiles (ADR-020), packaged next to the schemas as kpis/<task>/<version>/kpis.json.
val kpiDir = rootProject.layout.projectDirectory.dir("cartridge-task-profiles/kpis")

version = releaseVersion

java {
    toolchain { languageVersion.set(JavaLanguageVersion.of(21)) }
}

tasks.processResources {
    from(schemaDir) {
        include(schemaFiles)
        into("sk/ainet/cartridge/spec/$specVersion")
    }
    from(kpiDir) {
        include("**/kpis.json")
        into("sk/ainet/cartridge/spec/$specVersion/kpis")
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

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("com.networknt:json-schema-validator:1.5.6")
}

// The tests read the schemas and examples where they are edited, and the KPI profiles next to the task profiles.
tasks.test {
    useJUnitPlatform()
    inputs.dir(schemaDir).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(kpiDir).withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("spec.schema.dir", schemaDir.asFile.absolutePath)
    systemProperty("spec.kpis.dir", kpiDir.asFile.absolutePath)
}

// Published by vanniktech maven-publish, configured in gradle.properties (the repository's and this
// module's), as in the group's other repositories: no mavenPublishing {} block.
