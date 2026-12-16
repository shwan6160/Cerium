package com.neugran.cerium.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class LocalizedLore {
	private final List<String> fallbackLines;
	private final Map<String, List<String>> translations;

	private LocalizedLore(List<String> fallbackLines, Map<String, List<String>> translations) {
		this.fallbackLines = Collections.unmodifiableList(fallbackLines);
		this.translations = Collections.unmodifiableMap(translations);
	}

	public static LocalizedLore empty() {
		return new LocalizedLore(Collections.emptyList(), Collections.emptyMap());
	}

	public static LocalizedLore parse(JsonElement element) {
		if (element == null || element.isJsonNull()) {
			return empty();
		}
		if (element.isJsonArray()) {
			List<String> lines = parseStringList(element.getAsJsonArray());
			return new LocalizedLore(lines, Collections.emptyMap());
		}
		if (element.isJsonObject()) {
			Map<String, List<String>> map = new LinkedHashMap<>();
			for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
				if (entry.getValue() != null && entry.getValue().isJsonArray()) {
					String locale = entry.getKey().trim().toLowerCase(Locale.ROOT);
					if (!locale.isEmpty()) {
						map.put(locale, Collections.unmodifiableList(parseStringList(entry.getValue().getAsJsonArray())));
					}
				}
			}
			if (map.isEmpty()) {
				return empty();
			}
			List<String> fallback = map.getOrDefault("en_us", map.values().iterator().next());
			return new LocalizedLore(fallback, map);
		}
		return empty();
	}

	private static List<String> parseStringList(JsonArray array) {
		List<String> lines = new ArrayList<>();
		for (JsonElement item : array) {
			if (item != null && item.isJsonPrimitive()) {
				lines.add(item.getAsString());
			}
		}
		return lines;
	}

	public boolean isEmpty() {
		return fallbackLines.isEmpty() && translations.isEmpty();
	}

	public JsonArray toMinecraftLoreArray(String keyPrefix) {
		JsonArray array = new JsonArray();
		int maxLines = fallbackLines.size();
		for (List<String> lines : translations.values()) {
			maxLines = Math.max(maxLines, lines.size());
		}
		for (int i = 0; i < maxLines; i++) {
			JsonObject line = new JsonObject();
			line.addProperty("italic", false);
			String fallback = i < fallbackLines.size() ? fallbackLines.get(i) : "";
			if (translations.isEmpty()) {
				line.addProperty("text", fallback);
			} else {
				line.addProperty("translate", keyPrefix + "." + i);
				line.addProperty("fallback", fallback);
			}
			array.add(line);
		}
		return array;
	}

	public void collectTranslations(String keyPrefix, Map<String, Map<String, String>> localeTable) {
		for (Map.Entry<String, List<String>> entry : translations.entrySet()) {
			Map<String, String> langMap = localeTable.computeIfAbsent(entry.getKey(), ignored -> new LinkedHashMap<>());
			List<String> lines = entry.getValue();
			for (int i = 0; i < lines.size(); i++) {
				langMap.put(keyPrefix + "." + i, lines.get(i));
			}
		}
	}
}
