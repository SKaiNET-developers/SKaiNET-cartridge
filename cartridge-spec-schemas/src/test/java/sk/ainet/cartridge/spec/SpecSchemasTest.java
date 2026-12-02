package sk.ainet.cartridge.spec;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/**
 * The schemas as they are packaged: the example descriptors are valid, and the KPI rules of ADR-020 hold.
 *
 * <p>The descriptor schema repeats the KPI profile of asr/v1 as schema rules, so that a plain JSON Schema
 * validator rejects an unknown KPI or a baseline without its required KPIs. The profile file
 * (kpis.json) holds the definitions. {@link #descriptorSchemaAgreesWithTheAsrKpiProfile} keeps the two
 * in step.
 */
class SpecSchemasTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final List<String> CONDITIONS = List.of("pipeline", "device", "host");

    private static File dir(String property) {
        return new File(System.getProperty(property));
    }

    private static JsonNode read(File file) {
        try {
            return JSON.readTree(file);
        } catch (IOException e) {
            throw new IllegalStateException(file.toString(), e);
        }
    }

    private static JsonSchema schema(String name) {
        return JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
                .getSchema(read(new File(dir("spec.schema.dir"), name)));
    }

    private final JsonSchema descriptorSchema = schema("cartridge-descriptor.schema.json");
    private final JsonNode asrProfile = read(new File(dir("spec.kpis.dir"), "asr/v1/kpis.json"));

    private ObjectNode example() {
        return (ObjectNode) read(new File(dir("spec.schema.dir"), "asr-measurements.descriptor.json"));
    }

    private Set<ValidationMessage> errors(JsonNode descriptor) {
        return descriptorSchema.validate(descriptor);
    }

    /** The example with one change applied; the change must make it invalid. */
    private void assertInvalid(String what, Consumer<ObjectNode> change) {
        ObjectNode descriptor = example();
        change.accept(descriptor);
        assertFalse(errors(descriptor).isEmpty(), "expected a schema error: " + what);
    }

    private static ObjectNode baseline(ObjectNode descriptor) {
        return (ObjectNode) descriptor.get("measurements").get(0);
    }

    @Test
    void everyExampleDescriptorIsValid() {
        File[] files = dir("spec.schema.dir").listFiles((d, name) -> name.endsWith(".descriptor.json"));
        assertTrue(files != null && files.length > 0, "no example descriptors found");
        for (File file : files) {
            assertEquals(Set.of(), errors(read(file)), file.getName());
        }
    }

    @Test
    void theAsrKpiProfileIsValid() {
        assertEquals(Set.of(), schema("kpi-profile.schema.json").validate(asrProfile));
        assertEquals("asr/v1", asrProfile.get("task_profile").asText());
    }

    @Test
    void aKpiTheProfileDoesNotDefineIsRejected() {
        assertInvalid("unknown KPI", d -> ((ObjectNode) baseline(d).get("kpis")).put("latency_ms", 300));
        assertInvalid("unknown name under unmeasured", d -> ((ArrayNode) baseline(d).get("unmeasured")).add("latency_ms"));
    }

    @Test
    void aBaselineStatesEveryRequiredKpiOrListsItAsUnmeasured() {
        assertInvalid("wer neither measured nor unmeasured", d -> ((ObjectNode) baseline(d).get("kpis")).remove("wer"));
        ObjectNode moved = example();
        ((ObjectNode) baseline(moved).get("kpis")).remove("wer");
        ((ArrayNode) baseline(moved).get("unmeasured")).add("wer");
        assertEquals(Set.of(), errors(moved), "wer listed as unmeasured is a valid statement");
    }

    @Test
    void aStreamingCartridgeOwesStreamRtfInItsBaseline() {
        assertInvalid("streaming without stream_rtf", d -> ((ObjectNode) baseline(d).get("kpis")).remove("stream_rtf"));
        assertInvalid("streaming flavor without stream_rtf", d -> {
            ArrayNode unmeasured = (ArrayNode) d.get("flavors").get(0).get("measurements").get(0).get("unmeasured");
            for (int i = 0; i < unmeasured.size(); i++) {
                if (unmeasured.get(i).asText().equals("stream_rtf")) unmeasured.remove(i);
            }
        });
        ObjectNode batch = example();
        ((ObjectNode) batch.get("io")).put("mode", "batch");
        ((ObjectNode) baseline(batch).get("kpis")).remove("stream_rtf");
        assertEquals(Set.of(), errors(batch), "a batch cartridge does not owe stream_rtf");
    }

    @Test
    void aMeasuredNumberPinsItsRun() {
        assertInvalid("numbers without measured_with", d -> baseline(d).remove("measured_with"));
        assertInvalid("numbers without measured_on", d -> baseline(d).remove("measured_on"));
    }

    @Test
    void aConditionOutsideTheThreeIsRejected() {
        assertInvalid("unknown condition", d -> baseline(d).put("condition", "lab"));
    }

    /** Names, conditions and required KPIs of the schema's asr/v1 rules equal those of kpis.json. */
    @Test
    void descriptorSchemaAgreesWithTheAsrKpiProfile() {
        JsonNode rules = read(new File(dir("spec.schema.dir"), "cartridge-descriptor.schema.json"))
                .get("$defs").get("asrV1Measurement");
        Set<String> inSchema = new TreeSet<>();
        rules.get("properties").get("kpis").get("properties").fieldNames().forEachRemaining(inSchema::add);
        Set<String> inProfile = new TreeSet<>();
        asrProfile.get("kpis").forEach(k -> inProfile.add(k.get("name").asText()));
        assertEquals(inProfile, inSchema, "KPI names");
        Set<String> unmeasuredEnum = new TreeSet<>();
        rules.get("properties").get("unmeasured").get("items").get("enum").forEach(n -> unmeasuredEnum.add(n.asText()));
        assertEquals(inProfile, unmeasuredEnum, "names allowed under unmeasured");
        assertEquals("pipeline", asrProfile.get("baseline").get("condition").asText());

        List<String> requiredForBatch = new ArrayList<>();
        List<String> requiredForStreaming = new ArrayList<>();
        for (JsonNode kpi : asrProfile.get("kpis")) {
            if (!kpi.get("level").asText().equals("required")) continue;
            String name = kpi.get("name").asText();
            requiredForStreaming.add(name);
            if (!kpi.has("level_when")) requiredForBatch.add(name);
        }

        for (JsonNode kpi : asrProfile.get("kpis")) {
            String name = kpi.get("name").asText();
            Set<String> allowed = new TreeSet<>();
            kpi.get("conditions").forEach(c -> allowed.add(c.asText()));
            for (String condition : CONDITIONS) {
                // one measured KPI under one condition; in a baseline the other required KPIs are listed as unmeasured
                boolean valid = errors(with(entry(name, condition, requiredForStreaming), "streaming")).isEmpty();
                assertEquals(allowed.contains(condition), valid, name + " under " + condition);
            }
        }
        for (String mode : List.of("batch", "streaming")) {
            List<String> required = mode.equals("streaming") ? requiredForStreaming : requiredForBatch;
            assertEquals(Set.of(), errors(with(entry(null, "pipeline", required), mode)), mode + ": all required unmeasured");
            for (String missing : required) {
                List<String> rest = new ArrayList<>(required);
                rest.remove(missing);
                assertFalse(errors(with(entry(null, "pipeline", rest), mode)).isEmpty(), mode + ": " + missing + " not stated");
            }
        }
    }

    /** A measurement entry with at most one measured KPI; under `pipeline` the given KPIs are listed as unmeasured. */
    private ObjectNode entry(String measured, String condition, List<String> unmeasuredInBaseline) {
        ObjectNode entry = JSON.createObjectNode();
        entry.put("task_profile", "asr/v1").put("condition", condition);
        ObjectNode kpis = entry.putObject("kpis");
        if (measured != null) {
            kpis.put(measured, 0.5);
            entry.put("measured_on", "a device, 2026-12-01");
            ObjectNode pin = entry.putObject("measured_with");
            pin.put("cartridge_version", "1.0.0");
            pin.putObject("run").put("id", "run-1").put("date", "2026-12-01");
        }
        if (condition.equals("pipeline")) {
            ArrayNode unmeasured = entry.putArray("unmeasured");
            unmeasuredInBaseline.stream().filter(n -> !n.equals(measured)).forEach(unmeasured::add);
        }
        return entry;
    }

    private ObjectNode with(ObjectNode entry, String ioMode) {
        ObjectNode descriptor = example();
        ((ObjectNode) descriptor.get("io")).put("mode", ioMode);
        descriptor.putArray("measurements").add(entry);
        descriptor.remove("flavors");
        return descriptor;
    }
}
