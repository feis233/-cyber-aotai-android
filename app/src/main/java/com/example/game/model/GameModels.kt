package com.example.game.model

enum class GameScreenPhase {
    TITLE,
    SHOP,
    HIKING,
    ENDING,
}

enum class CameraMode(val label: String) {
    GOD_VIEW("上帝视角"),
    OVER_SHOULDER("近景越肩"),
}

enum class BiomeType {
    VALLEY_FOREST,      // 塘口村 / 柴胡山村
    STEEP_SLOPE,        // 火烧坡
    LARCH_FOREST,       // 2900营地 / 2800营地
    BONSAI_MEADOW,      // 盆景园
    ALPINE_PASS,        // 白起庙 / 南天门垭口
    NAVIGATION_TOWER,   // 导航架 (鳌山)
    ALPINE_MEADOW,      // 药王庙 / 西塬营地
    KNIFE_RIDGE,        // 麦秸岭 (刀背梁)
    CAMP_VALLEY,        // 水窝子营地
    BOULDER_SEA,        // 飞机梁 / 九重石海
    PYRAMID_PEAKS,      // 金字塔
    CAIRN_FIELD,        // 万仙阵 & 雷公庙
    HIGH_PLATEAU,       // 东跑马梁
    GLACIAL_LAKE,       // 大爷海
    SUMMIT_PEAK,        // 拔仙台
}

enum class WeatherType(
    val label: String,
    val tempDelta: Float,
    val wetnessPerHour: Float,
    val staminaDrag: Float,
    val sanityDelta: Float,
    val visibilityFactor: Float, // 0.0 = clear, 1.0 = whiteout
) {
    CLEAR("晴朗微风", 2.0f, -5.0f, 1.0f, 3.0f, 0.08f),
    CLOUD_SEA("云海翻涌", 0.5f, 2.0f, 1.05f, 5.0f, 0.22f),
    DENSE_FOG("白雾锁山", -2.5f, 10.0f, 1.18f, -5.0f, 0.72f),
    COLD_RAIN("冻雨夹雪", -5.0f, 24.0f, 1.28f, -7.0f, 0.58f),
    GALE_WIND("十级横风", -8.0f, 6.0f, 1.38f, -8.0f, 0.38f),
    BLIZZARD("致命暴风雪", -14.0f, 20.0f, 1.62f, -14.0f, 0.92f),
}

data class RouteNode(
    val index: Int,
    val name: String,
    val subtitle: String,
    val altitudeM: Int,
    val distanceFromPrevKm: Float,
    val biome: BiomeType,
    val canCamp: Boolean,
    val hasWater: Boolean,
    val canRetreat: Boolean,
    val windExposure: Float, // 0.3 (sheltered valley) to 1.6 (exposed knife ridge)
    val terrainDescription: String,
    val recommendedDay: Int,
)

enum class GearCategory(val label: String) {
    SHELTER("宿营背负"),
    CLOTHING("防寒冲锋"),
    TOOLS("导航工具"),
    SUPPLIES("高能补给"),
}

data class GearItem(
    val id: String,
    val name: String,
    val category: GearCategory,
    val price: Int,
    val weightKg: Float,
    val description: String,
    val isConsumable: Boolean = false,
    val maxQuantity: Int = 1,
    val thermalInsulation: Float = 0f,
    val waterproofRating: Float = 0f,
    val campWarmthBonus: Float = 0f,
    val staminaSavingRatio: Float = 0f,
    val extraWeightAllowanceKg: Float = 0f,
    // Consumable immediate effects
    val hungerRestore: Float = 0f,
    val staminaRestore: Float = 0f,
    val bodyTempRestore: Float = 0f,
    val sanityRestore: Float = 0f,
    val wetnessReduce: Float = 0f,
    val curesInjury: Boolean = false,
    val curesAltitudeSickness: Boolean = false,
)

enum class StatusEffect(val label: String, val isSevere: Boolean) {
    MILD_HYPOTHERMIA("轻度失温", false),
    SEVERE_HYPOTHERMIA("重度失温", true),
    ALTITUDE_SICKNESS("高原反应", false),
    ANKLE_SPRAIN("脚踝扭伤", false),
    EXHAUSTION("体能透支", true),
    HALLUCINATION("精神幻觉", true),
}

enum class YuanshanQuestState {
    NOT_MET,
    GAVE_FULL_FOOD,   // Gave 5 rations at 南天门垭口
    GAVE_PARTIAL,     // Gave 1 ration
    IGNORED,
    RESCUED,          // Called rescue at 大爷海 after giving 5 rations
}

data class EventChoice(
    val id: String,
    val title: String,
    val hint: String,
    val enabled: Boolean = true,
    val disabledReason: String? = null,
)

data class GameEvent(
    val id: String,
    val title: String,
    val narrative: String,
    val tag: String,
    val isUrgent: Boolean = false,
    val choices: List<EventChoice>,
)

data class ExpeditionLogEntry(
    val id: Long,
    val day: Int,
    val timeLabel: String,
    val nodeName: String,
    val message: String,
    val isWarning: Boolean = false,
    val isHighlight: Boolean = false,
)

enum class EndingType {
    VICTORY_HERO_RESCUE,    // 登顶拔仙台 + 成功救出远山
    VICTORY_CLASSIC,        // 成功完成鳌太线大穿越
    SAFE_RETREAT,           // 敬畏自然，在可下撤节点安全撤离
    DEATH_HYPOTHERMIA,      // 失温遇难
    DEATH_EXHAUSTION,       // 体能耗尽/滑坠遇难
    DEATH_STARVATION,       // 饥寒衰竭
    DEATH_SANITY,           // 精神崩溃迷失石海
}

data class EndingSummary(
    val type: EndingType,
    val title: String,
    val subtitle: String,
    val epilogue: String,
    val survivalRating: String,
    val daysElapsed: Int,
    val maxAltitudeM: Int,
    val totalDistanceKm: Float,
    val cyberKarma: Int,
    val yuanshanState: YuanshanQuestState,
    val finalNodeName: String,
)

data class GameUiState(
    val phase: GameScreenPhase = GameScreenPhase.TITLE,
    // Shop state
    val initialBudget: Int = 20000,
    val remainingBudget: Int = 20000,
    val maxPackWeightKg: Float = 25.0f,
    val inventory: Map<String, Int> = emptyMap(),
    // Core survival vitals (faithful to cyberhiking.com)
    val bodyTempC: Float = 37.0f,      // 30.0 (fatal) .. 37.5
    val stamina: Float = 100f,         // 0 .. 100
    val hunger: Float = 100f,          // 0 .. 100
    val sanity: Float = 100f,          // 0 .. 100
    val wetness: Float = 0f,           // 0 .. 100 (%)
    val cyberKarma: Int = 0,           // 赛博功德
    // Expedition timeline & location
    val currentNodeIndex: Int = 0,
    val day: Int = 1,
    val hourOfDay: Float = 7.5f,       // 07:30 start at 塘口村
    val weather: WeatherType = WeatherType.CLEAR,
    val ambientTempC: Float = 10.5f,
    val totalDistanceKm: Float = 0f,
    val maxAltitudeReachedM: Int = 1780,
    // Active statuses & narrative
    val statusEffects: Set<StatusEffect> = emptySet(),
    val yuanshanQuest: YuanshanQuestState = YuanshanQuestState.NOT_MET,
    val visitedMemorial: Boolean = false,
    val ateDayehaiNoodles: Boolean = false,
    val activeEvent: GameEvent? = null,
    val logs: List<ExpeditionLogEntry> = emptyList(),
    // 3D traversal & camera state
    val isMarching: Boolean = false,
    val marchProgress: Float = 0f,     // 0f..1f animation along 3D trail
    val isCamping: Boolean = false,
    val cameraMode: CameraMode = CameraMode.GOD_VIEW,
    // Overlays & ending
    val showPackSheet: Boolean = false,
    val showRouteSheet: Boolean = false,
    val ending: EndingSummary? = null,
) {
    val currentWeightKg: Float
        get() = inventory.entries.sumOf { (id, qty) ->
            val item = com.example.game.data.GearCatalogData.byId(id)
            ((item?.weightKg ?: 0f) * qty).toDouble()
        }.toFloat()

    val isOverweight: Boolean
        get() = currentWeightKg > maxPackWeightKg

    val formattedTime: String
        get() {
            val h = hourOfDay.toInt().coerceIn(0, 23)
            val m = ((hourOfDay - h) * 60).toInt().coerceIn(0, 59)
            return "%02d:%02d".format(h, m)
        }
}
