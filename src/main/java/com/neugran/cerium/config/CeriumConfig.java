package com.neugran.cerium.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class CeriumConfig {
	public static final int MIN_ENCHANTMENT_LEVEL = 1;
	public static final int MAX_ENCHANTMENT_LEVEL = 255;
	public static final int DEFAULT_MAX_LEVEL = 10;
	public static final int DEFAULT_ANVIL_COST_CAP = 39;
	public static final int DEFAULT_TOO_EXPENSIVE_LIMIT = 40;

	private int defaultMaxLevel;
	private boolean excludeSingleLevelEnchantments;
	private Map<String, Integer> enchantmentMaxLevels;
	private int anvilCostCap;
	private boolean disableTooExpensive;
	private int tooExpensiveLimit;
	private ResourcePackConfig resourcePack;
	private PortalLinkingConfig portalLinking;

	public CeriumConfig() {
		this(
			DEFAULT_MAX_LEVEL,
			true,
			new LinkedHashMap<>(),
			DEFAULT_ANVIL_COST_CAP,
			true,
			DEFAULT_TOO_EXPENSIVE_LIMIT,
			ResourcePackConfig.defaults(),
			PortalLinkingConfig.defaults()
		);
	}

	public CeriumConfig(
		int defaultMaxLevel,
		boolean excludeSingleLevelEnchantments,
		Map<String, Integer> enchantmentMaxLevels,
		int anvilCostCap,
		boolean disableTooExpensive,
		int tooExpensiveLimit
	) {
		this(
			defaultMaxLevel,
			excludeSingleLevelEnchantments,
			enchantmentMaxLevels,
			anvilCostCap,
			disableTooExpensive,
			tooExpensiveLimit,
			ResourcePackConfig.defaults(),
			PortalLinkingConfig.defaults()
		);
	}

	public CeriumConfig(
		int defaultMaxLevel,
		boolean excludeSingleLevelEnchantments,
		Map<String, Integer> enchantmentMaxLevels,
		int anvilCostCap,
		boolean disableTooExpensive,
		int tooExpensiveLimit,
		ResourcePackConfig resourcePack
	) {
		this(
			defaultMaxLevel,
			excludeSingleLevelEnchantments,
			enchantmentMaxLevels,
			anvilCostCap,
			disableTooExpensive,
			tooExpensiveLimit,
			resourcePack,
			PortalLinkingConfig.defaults()
		);
	}

	public CeriumConfig(
		int defaultMaxLevel,
		boolean excludeSingleLevelEnchantments,
		Map<String, Integer> enchantmentMaxLevels,
		int anvilCostCap,
		boolean disableTooExpensive,
		int tooExpensiveLimit,
		ResourcePackConfig resourcePack,
		PortalLinkingConfig portalLinking
	) {
		this.defaultMaxLevel = clampEnchantmentLevel(defaultMaxLevel);
		this.excludeSingleLevelEnchantments = excludeSingleLevelEnchantments;
		this.enchantmentMaxLevels = sanitizeOverrides(enchantmentMaxLevels);
		this.anvilCostCap = Math.max(0, anvilCostCap);
		this.disableTooExpensive = disableTooExpensive;
		this.tooExpensiveLimit = Math.max(1, tooExpensiveLimit);
		this.resourcePack = resourcePack == null ? ResourcePackConfig.defaults() : resourcePack.sanitized();
		this.portalLinking = portalLinking == null ? PortalLinkingConfig.defaults() : portalLinking.sanitized();
	}

	public static CeriumConfig defaults() {
		return new CeriumConfig();
	}

	public CeriumConfig sanitized() {
		return new CeriumConfig(
			this.defaultMaxLevel,
			this.excludeSingleLevelEnchantments,
			this.enchantmentMaxLevels,
			this.anvilCostCap,
			this.disableTooExpensive,
			this.tooExpensiveLimit,
			this.resourcePack,
			this.portalLinking
		);
	}

	public static int clampEnchantmentLevel(int level) {
		return Math.clamp(level, MIN_ENCHANTMENT_LEVEL, MAX_ENCHANTMENT_LEVEL);
	}

	private static Map<String, Integer> sanitizeOverrides(Map<String, Integer> raw) {
		if (raw == null || raw.isEmpty()) {
			return Collections.emptyMap();
		}
		Map<String, Integer> clean = new LinkedHashMap<>();
		for (Map.Entry<String, Integer> entry : raw.entrySet()) {
			String key = entry.getKey();
			Integer value = entry.getValue();
			if (key == null || value == null) {
				continue;
			}
			String trimmed = key.trim();
			if (trimmed.isEmpty()) {
				continue;
			}
			clean.put(trimmed, clampEnchantmentLevel(value));
		}
		return Collections.unmodifiableMap(clean);
	}

	public int defaultMaxLevel() {
		return defaultMaxLevel;
	}

	public boolean excludeSingleLevelEnchantments() {
		return excludeSingleLevelEnchantments;
	}

	public Map<String, Integer> enchantmentMaxLevels() {
		return enchantmentMaxLevels;
	}

	public int anvilCostCap() {
		return anvilCostCap;
	}

	public boolean disableTooExpensive() {
		return disableTooExpensive;
	}

	public int tooExpensiveLimit() {
		return tooExpensiveLimit;
	}

	public ResourcePackConfig resourcePack() {
		return resourcePack == null ? ResourcePackConfig.defaults() : resourcePack;
	}

	public PortalLinkingConfig portalLinking() {
		return portalLinking == null ? PortalLinkingConfig.defaults() : portalLinking;
	}

	public static final class PortalLinkingConfig {
		private boolean enabled;
		private boolean reuseUnpairedExistingPortal;
		private boolean applyToPlayers;
		private boolean applyToVehicles;
		private boolean applyToOtherEntities;

		public PortalLinkingConfig() {
			this(true, true, true, true, false);
		}

		public PortalLinkingConfig(boolean enabled, boolean reuseUnpairedExistingPortal) {
			this(enabled, reuseUnpairedExistingPortal, true, true, false);
		}

		public PortalLinkingConfig(
			boolean enabled,
			boolean reuseUnpairedExistingPortal,
			boolean applyToPlayers,
			boolean applyToVehicles,
			boolean applyToOtherEntities
		) {
			this.enabled = enabled;
			this.reuseUnpairedExistingPortal = reuseUnpairedExistingPortal;
			this.applyToPlayers = applyToPlayers;
			this.applyToVehicles = applyToVehicles;
			this.applyToOtherEntities = applyToOtherEntities;
		}

		public static PortalLinkingConfig defaults() {
			return new PortalLinkingConfig();
		}

		public PortalLinkingConfig sanitized() {
			return new PortalLinkingConfig(
				enabled,
				reuseUnpairedExistingPortal,
				applyToPlayers,
				applyToVehicles,
				applyToOtherEntities
			);
		}

		public boolean enabled() {
			return enabled;
		}

		public boolean reuseUnpairedExistingPortal() {
			return reuseUnpairedExistingPortal;
		}

		public boolean applyToPlayers() {
			return applyToPlayers;
		}

		public boolean applyToVehicles() {
			return applyToVehicles;
		}

		public boolean applyToOtherEntities() {
			return applyToOtherEntities;
		}

		public boolean shouldApply(boolean isPlayer, boolean isVehicle) {
			if (!enabled) {
				return false;
			}
			if (isPlayer) {
				return applyToPlayers;
			}
			if (isVehicle) {
				return applyToVehicles;
			}
			return applyToOtherEntities;
		}
	}

	public static final class ResourcePackConfig {
		private boolean enabled;
		private String publicUrl;
		private boolean required;
		private String prompt;
		private EmbeddedHttpConfig embeddedHttp;

		public ResourcePackConfig() {
			this(true, "", false, "", EmbeddedHttpConfig.defaults());
		}

		public ResourcePackConfig(
			boolean enabled,
			String publicUrl,
			boolean required,
			String prompt,
			EmbeddedHttpConfig embeddedHttp
		) {
			this.enabled = enabled;
			this.publicUrl = publicUrl == null ? "" : publicUrl.trim();
			this.required = required;
			this.prompt = prompt == null ? "" : prompt.trim();
			this.embeddedHttp = embeddedHttp == null ? EmbeddedHttpConfig.defaults() : embeddedHttp.sanitized();
		}

		public static ResourcePackConfig defaults() {
			return new ResourcePackConfig();
		}

		public ResourcePackConfig sanitized() {
			return new ResourcePackConfig(enabled, publicUrl, required, prompt, embeddedHttp);
		}

		public boolean enabled() {
			return enabled;
		}

		public String publicUrl() {
			return publicUrl;
		}

		public boolean required() {
			return required;
		}

		public String prompt() {
			return prompt;
		}

		public EmbeddedHttpConfig embeddedHttp() {
			return embeddedHttp == null ? EmbeddedHttpConfig.defaults() : embeddedHttp;
		}
	}

	public static final class EmbeddedHttpConfig {
		public static final String DEFAULT_BIND_HOST = "127.0.0.1";
		public static final int DEFAULT_PORT = 25580;

		private boolean enabled;
		private String bindHost;
		private int port;

		public EmbeddedHttpConfig() {
			this(false, DEFAULT_BIND_HOST, DEFAULT_PORT);
		}

		public EmbeddedHttpConfig(boolean enabled, String bindHost, int port) {
			this.enabled = enabled;
			this.bindHost = (bindHost == null || bindHost.isBlank()) ? DEFAULT_BIND_HOST : bindHost.trim();
			this.port = Math.clamp(port, 1, 65535);
		}

		public static EmbeddedHttpConfig defaults() {
			return new EmbeddedHttpConfig();
		}

		public EmbeddedHttpConfig sanitized() {
			return new EmbeddedHttpConfig(enabled, bindHost, port);
		}

		public boolean enabled() {
			return enabled;
		}

		public String bindHost() {
			return bindHost;
		}

		public int port() {
			return port;
		}
	}
}
