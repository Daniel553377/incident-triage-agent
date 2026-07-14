package com.unlimit.triage.orchestrator.adapter.out.knowledge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.unlimit.triage.orchestrator.application.port.out.KnowledgeBasePort;
import com.unlimit.triage.orchestrator.domain.model.ExtractedSignals;
import com.unlimit.triage.orchestrator.domain.model.KnowledgeContext;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class JsonResourceKnowledgeBaseAdapter implements KnowledgeBasePort {

    private static final int TOP_K = 2;
    private static final Set<String> STOPWORDS = Set.of(
            "the", "and", "for", "are", "was", "with", "from", "that", "this",
            "some", "many", "when", "into", "call", "calls", "have", "has");

    private final String serviceCatalog;
    private final List<PastIncident> pastIncidents;

    public JsonResourceKnowledgeBaseAdapter(String serviceCatalog, List<PastIncident> pastIncidents) {
        this.serviceCatalog = serviceCatalog;
        this.pastIncidents = List.copyOf(pastIncidents);
    }

    public static JsonResourceKnowledgeBaseAdapter fromClasspath(ObjectMapper mapper) {
        String catalog = buildCatalog(readResource(mapper, "knowledge/services.json"));
        List<PastIncident> incidents = readIncidents(readResource(mapper, "knowledge/incidents.json"));
        return new JsonResourceKnowledgeBaseAdapter(catalog, incidents);
    }

    @Override
    public KnowledgeContext retrieve(String incidentText, ExtractedSignals signals) {
        Set<String> query = tokenize(incidentText + " " + signalsText(signals));

        List<String> relevant = pastIncidents.stream()
                .map(incident -> new Scored(incident, overlap(query, tokenize(incident.text()))))
                .filter(scored -> scored.score() > 0)
                .sorted(Comparator.comparingInt(Scored::score).reversed())
                .limit(TOP_K)
                .map(scored -> "[" + scored.incident().id() + "] " + scored.incident().text())
                .toList();

        return new KnowledgeContext(serviceCatalog, relevant);
    }

    private static int overlap(Set<String> query, Set<String> document) {
        int count = 0;
        for (String token : query) {
            if (document.contains(token)) {
                count++;
            }
        }
        return count;
    }

    private static Set<String> tokenize(String text) {
        Set<String> tokens = new HashSet<>();
        for (String raw : text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (raw.length() >= 3 && !STOPWORDS.contains(raw)) {
                tokens.add(raw);
            }
        }
        return tokens;
    }

    private static String signalsText(ExtractedSignals signals) {
        if (signals == null) {
            return "";
        }
        List<String> all = new ArrayList<>();
        all.addAll(signals.services());
        all.addAll(signals.errorCodes());
        all.addAll(signals.providers());
        return String.join(" ", all);
    }

    private static JsonNode readResource(ObjectMapper mapper, String path) {
        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("knowledge resource not found on classpath: " + path);
            }
            return mapper.readTree(in);
        } catch (IOException e) {
            throw new IllegalStateException("failed to read knowledge resource " + path + ": " + e.getMessage(), e);
        }
    }

    private static String buildCatalog(JsonNode root) {
        StringBuilder sb = new StringBuilder();
        JsonNode services = root.get("services");
        if (services != null && services.isArray()) {
            for (JsonNode service : services) {
                sb.append("- ").append(text(service, "name")).append(": ")
                        .append(text(service, "description")).append('\n');
            }
        }
        JsonNode notes = root.get("notes");
        if (notes != null && notes.isArray() && !notes.isEmpty()) {
            sb.append("General notes:\n");
            for (JsonNode note : notes) {
                sb.append("- ").append(note.asText()).append('\n');
            }
        }
        return sb.toString().strip();
    }

    private static List<PastIncident> readIncidents(JsonNode root) {
        List<PastIncident> incidents = new ArrayList<>();
        JsonNode array = root.get("incidents");
        if (array != null && array.isArray()) {
            for (JsonNode node : array) {
                incidents.add(new PastIncident(text(node, "id"), text(node, "text")));
            }
        }
        return incidents;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null ? "" : value.asText();
    }

    public record PastIncident(String id, String text) {
    }

    private record Scored(PastIncident incident, int score) {
    }
}
