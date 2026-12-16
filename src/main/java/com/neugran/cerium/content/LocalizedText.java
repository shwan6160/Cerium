package com.neugran.cerium.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class LocalizedText {
	private final String fallback;
	private final Map<String, String> translations;

	private LocalizedText(String fallback, Map<String, String> translations) {
		this.fallback = fallback;
		this.translations = Collections.unmodifiableMap(translations);
	}

	public static LocalizedText parse(JsonElement element, String defaultFallback) {
		if (element == null || element.isJsonNull()) {
			return new LocalizedText(defaultFallback, Collections.emptyMap());
		}
		if (element.isJsonPrimitive()) {
			String text = element.getAsString();
			return new LocalizedText(text, Collections.emptyMap());
		}
		if (element.isJsonObject()) {
			Map<String, String> map = new LinkedHashMap<>();
			for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
				if (entry.getValue() != null && entry.getValue().isJsonPrimitive()) {
					String locale = entry.getKey().trim().toLowerCase(Locale.ROOT);
					if (!locale.isEmpty()) {
						map.put(locale, entry.getValue().getAsString());
					}
				}
			}
			if (map.isEmpty()) {
				return new LocalizedText(defaultFallback, Collections.emptyMap());
			}
			String fallback = map.getOrDefault("en_us", map.values().iterator().next());
			return new LocalizedText(fallback, map);
		}
		return new LocalizedText(defaultFallback, Collections.emptyMap());
	}

	public String fallback() {
		return fallback;
	}

	public Map<String, String> translations() {
		return translations;
	}

	public boolean hasTranslations() {
		return !translations.isEmpty();
	}

	public JsonObject toMinecraftComponent(String translationKey) {
		JsonObject obj = new JsonObject();
		if (translations.isEmpty()) {
			obj.addProperty("text", fallback);
		} else {
			obj.addProperty("translate", translationKey);
			obj.addProperty("fallback", fallback);
		}
		return obj;
	}

	public void collectTranslations(String translationKey, Map<String, Map<String, String>> localeTable) {
		for (Map.Entry<String, String> entry : translations.entrySet()) {
			localeTable.computeIfAbsent(entry.getKey(), ignored -> new LinkedHashMap<>())
				.put(translationKey, entry.getValue());
		}
	}
}
