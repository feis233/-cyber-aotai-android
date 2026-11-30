package com.example.game.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.data.AoTaiRouteData
import com.example.game.data.EventEngine
import com.example.game.data.GearCatalogData
import com.example.game.model.CameraMode
import com.example.game.model.EndingSummary
import com.example.game.model.EndingType
import com.example.game.model.ExpeditionLogEntry
import com.example.game.model.GameScreenPhase
import com.example.game.model.GameUiState
import com.example.game.model.RouteNode
import com.example.game.model.StatusEffect
import com.example.game.model.WeatherType
import com.example.game.model.YuanshanQuestState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class CyberHikingViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var logCounter = 1L

    fun openShop() {
        _uiState.value = GameUiState(
            phase = GameScreenPhase.SHOP,
            initialBudget = GearCatalogData.INITIAL_BUDGET,
            remainingBudget = GearCatalogData.INITIAL_BUDGET,
            maxPackWeightKg = GearCatalogData.BASE_PACK_LIMIT_KG,
            inventory = emptyMap(),
        )
    }

    fun returnToTitle() {
        _uiState.value = GameUiState(phase = GameScreenPhase.TITLE)
    }

    fun applyRecommendedLoadout() {
        val loadout = GearCatalogData.recommendedLoadout
        val cost = loadout.entries.sumOf { (id, qty) ->
            (GearCatalogData.byId(id)?.price ?: 0) * qty
        }
        val packLimit = if ((loadout["pack_65l"] ?: 0) > 0) {
            GearCatalogData.UPGRADED_PACK_LIMIT_KG
        } else {
            GearCatalogData.BASE_PACK_LIMIT_KG
        }
        _uiState.update {
            it.copy(
                inventory = loadout,
                remainingBudget = (it.initialBudget - cost).coerceAtLeast(0),
                maxPackWeightKg = packLimit,
            )
        }
    }

    fun clearLoadout() {
        _uiState.update {
            it.copy(
                inventory = emptyMap(),
                remainingBudget = it.initialBudget,
                maxPackWeightKg = GearCatalogData.BASE_PACK_LIMIT_KG,
            )
        }
    }

    fun adjustGearQuantity(itemId: String, delta: Int) {
        val item = GearCatalogData.byId(itemId) ?: return
        _uiState.update { state ->
            val currentQty = state.inventory[itemId] ?: 0
            val targetQty = (currentQty + delta).coerceIn(0, item.maxQuantity)
            if (targetQty == currentQty) return@update state

            val costDiff = (targetQty - currentQty) * item.price
            if (costDiff > state.remainingBudget) return@update state

            val nextInv = state.inventory.toMutableMap()
            if (targetQty == 0) nextInv.remove(itemId) else nextInv[itemId] = targetQty

            val nextPackLimit = if ((nextInv["pack_65l"] ?: 0) > 0) {
                GearCatalogData.UPGRADED_PACK_LIMIT_KG
            } else {
                GearCatalogData.BASE_PACK_LIMIT_KG
            }

            state.copy(
                inventory = nextInv,
                remainingBudget = state.remainingBudget - costDiff,
                maxPackWeightKg = nextPackLimit,
            )
        }
    }

    fun startExpedition() {
        val state = _uiState.value
        if (state.isOverweight) return
        val startNode = AoTaiRouteData.getNode(0)
        val initialWeather = WeatherType.CLEAR
        val ambient = computeAmbientTemp(startNode.altitudeM, initialWeather, 7.5f)
        val startLog = makeLog(
            day = 1,
            hour = 7.5f,
            nodeName = startNode.name,
            message = "清晨07:30，背负 ${"%.1f".format(state.currentWeightKg)}kg 装备从塘口村出发，目标：秦岭中华龙脊·拔仙台(3767m)！",
            isHighlight = true,
        )
        val noticeLog = makeLog(
            day = 1,
            hour = 7.5f,
            nodeName = startNode.name,
            message = "村口石碑贴着寻人启事：28岁驴友「远山」一周前失联于南天门附近，家属悬赏5万元。",
        )
        _uiState.update {
            it.copy(
                phase = GameScreenPhase.HIKING,
                currentNodeIndex = 0,
                day = 1,
                hourOfDay = 7.5f,
                weather = initialWeather,
                ambientTempC = ambient,
                bodyTempC = 37.0f,
                stamina = 100f,
                hunger = 100f,
                sanity = 100f,
                wetness = 0f,
                cyberKarma = 0,
                totalDistanceKm = 0f,
                maxAltitudeReachedM = startNode.altitudeM,
                statusEffects = emptySet(),
                yuanshanQuest = YuanshanQuestState.NOT_MET,
                visitedMemorial = false,
                ateDayehaiNoodles = false,
                activeEvent = null,
                isMarching = false,
                marchProgress = 0f,
                isCamping = false,
                logs = listOf(noticeLog, startLog),
                ending = null,
            )
        }
    }

    fun cycleCameraMode() {
        _uiState.update { state ->
            val modes = CameraMode.entries
            val next = modes[(modes.indexOf(state.cameraMode) + 1) % modes.size]
            state.copy(cameraMode = next)
        }
    }

    fun togglePackSheet(show: Boolean) {
        _uiState.update { it.copy(showPackSheet = show) }
    }

    fun toggleRouteSheet(show: Boolean) {
        _uiState.update { it.copy(showRouteSheet = show) }
    }

    fun advanceToNextNode() {
        val current = _uiState.value
        if (current.isMarching || current.activeEvent != null || current.phase != GameScreenPhase.HIKING) return
        val nextIndex = current.currentNodeIndex + 1
        if (nextIndex >= AoTaiRouteData.nodes.size) return

        val fromNode = AoTaiRouteData.getNode(current.currentNodeIndex)
        val toNode = AoTaiRouteData.getNode(nextIndex)

        // Launch smooth 3D walking choreography (~1.4 seconds) before resolving node arrival
        viewModelScope.launch {
            _uiState.update { it.copy(isMarching = true, isCamping = false, marchProgress = 0f) }
            val steps = 28
            for (i in 1..steps) {
                delay(45L)
                _uiState.update { it.copy(marchProgress = i / steps.toFloat()) }
            }
            resolveAdvanceStep(fromNode, toNode)
        }
    }

    private fun resolveAdvanceStep(fromNode: RouteNode, toNode: RouteNode) {
        _uiState.update { state ->
            val nextWeather = rollNextWeather(toNode, state.weather)
            val elevationGainM = (toNode.altitudeM - fromNode.altitudeM).coerceAtLeast(0)
            val elevationDropM = (fromNode.altitudeM - toNode.altitudeM).coerceAtLeast(0)
            val distKm = toNode.distanceFromPrevKm

            // Gear stats
            val insulation = totalThermalInsulation(state.inventory)
            val waterproof = totalWaterproof(state.inventory)
            val staminaSave = totalStaminaSaving(state.inventory)
            val hasHeadlamp = (state.inventory["headlamp"] ?: 0) > 0
            val hasSprain = StatusEffect.ANKLE_SPRAIN in state.statusEffects
            val hasAltSick = StatusEffect.ALTITUDE_SICKNESS in state.statusEffects

            // Duration in hours (authentic Ao-Tai pacing: ~1.5h to 3.8h per segment)
            val weightRatio = 1f + max(0f, state.currentWeightKg - 9.0f) * 0.036f
            val baseHours = (distKm * 0.42f + elevationGainM / 420f + elevationDropM / 900f).coerceIn(1.2f, 4.2f)
            val travelHours = baseHours * nextWeather.staminaDrag * (if (hasSprain) 1.30f else 1.0f)

            val (nextDay, nextHour) = advanceClock(state.day, state.hourOfDay, travelHours)
            val isNightMarch = nextHour >= 19.5f || nextHour < 5.5f
            val ambientTemp = computeAmbientTemp(toNode.altitudeM, nextWeather, nextHour)

            // 1. Wetness accumulation (rain, fog, blizzard, heavy sweat)
            val rainWet = nextWeather.wetnessPerHour * travelHours * (1f - waterproof.coerceAtMost(0.82f))
            val sweatWet = if (elevationGainM > 350) 5f else 1.5f
            val nextWetness = (state.wetness + rainWet + sweatWet).coerceIn(0f, 100f)

            // 2. Stamina consumption (exact cyberhiking weight + climb + poles trade-off)
            var staminaDrain = (distKm * 3.1f + elevationGainM / 42f + elevationDropM / 110f) *
                weightRatio * nextWeather.staminaDrag * (1f - staminaSave.coerceAtMost(0.35f))
            if (state.hunger < 25f) staminaDrain *= 1.30f
            if (hasAltSick) staminaDrain *= 1.22f
            if (hasSprain) staminaDrain *= 1.25f
            val nextStamina = (state.stamina - staminaDrain).coerceIn(0f, 100f)

            // 3. Hunger drain
            val hungerDrain = travelHours * 4.8f + elevationGainM / 160f + (if (ambientTemp < -4f) 3.5f else 0f)
            val nextHunger = (state.hunger - hungerDrain).coerceIn(0f, 100f)

            // 4. Body Temperature thermodynamics (core killer in cyberhiking!)
            val windChill = toNode.windExposure * (if (nextWeather == WeatherType.GALE_WIND || nextWeather == WeatherType.BLIZZARD) 5.5f else 1.8f)
            val effectiveCold = (10f - (ambientTemp - windChill)).coerceAtLeast(0f) // positive when cold
            val coldLoad = (effectiveCold - insulation * 2.7f).coerceAtLeast(0f)
            val wetnessAmp = 1f + (nextWetness / 52f)
            val hungerAmp = if (nextHunger < 20f) 1.45f else 1.0f
            var tempDelta = -(coldLoad * 0.065f * travelHours * wetnessAmp * hungerAmp)
            // Walking generates modest metabolic heat if insulated & dry & fed
            if (coldLoad < 2.5f && nextWetness < 30f && nextHunger > 30f) {
                tempDelta += 0.35f
            }
            if (isNightMarch) tempDelta -= 0.75f
            val nextBodyTemp = (state.bodyTempC + tempDelta).coerceIn(28.0f, 37.2f)

            // 5. Sanity (SAN)
            var sanDelta = nextWeather.sanityDelta
            if (isNightMarch) sanDelta -= if (hasHeadlamp) 5f else 16f
            if (nextBodyTemp < 34.5f) sanDelta -= 8f
            if (nextHunger < 20f) sanDelta -= 7f
            if (toNode.index == 18) sanDelta += 25f // Summit 拔仙台 euphoria!
            val nextSanity = (state.sanity + sanDelta).coerceIn(0f, 100f)

            // 6. Status Effects evaluation (including Altitude Sickness > 3350m)
            val nextEffects = state.statusEffects.toMutableSet()
            if (toNode.altitudeM >= 3350 && StatusEffect.ALTITUDE_SICKNESS !in nextEffects) {
                val altRisk = ((toNode.altitudeM - 3200) / 1000f) * 0.28f * (if (nextStamina < 35f) 1.5f else 1f)
                if (Random.nextFloat() < altRisk) {
                    nextEffects.add(StatusEffect.ALTITUDE_SICKNESS)
                }
            }
            if (toNode.altitudeM < 2900) {
                nextEffects.remove(StatusEffect.ALTITUDE_SICKNESS)
            }
            updateDerivedStatuses(nextEffects, nextBodyTemp, nextStamina, nextSanity)

            val newLogs = state.logs.toMutableList()
            val arriveMsg = buildString {
                append("历时${"%.1f".format(travelHours)}h抵达【${toNode.name}】(${toNode.altitudeM}m)，天气：${nextWeather.label}，气温${"%.1f".format(ambientTemp)}℃。")
                if (nextBodyTemp < 34.5f) append(" 警告：核心体温骤降至${"%.1f".format(nextBodyTemp)}℃，失温风险极高！")
                if (isNightMarch) append(" 夜幕已降临，山脊寒气逼人。")
            }
            newLogs.add(
                0,
                makeLog(
                    day = nextDay,
                    hour = nextHour,
                    nodeName = toNode.name,
                    message = arriveMsg,
                    isWarning = nextBodyTemp < 34.5f || nextStamina < 20f || isNightMarch,
                    isHighlight = toNode.index == 18 || toNode.index == 19,
                ),
            )

            var updated = state.copy(
                currentNodeIndex = toNode.index,
                day = nextDay,
                hourOfDay = nextHour,
                weather = nextWeather,
                ambientTempC = ambientTemp,
                bodyTempC = nextBodyTemp,
                stamina = nextStamina,
                hunger = nextHunger,
                sanity = nextSanity,
                wetness = nextWetness,
                totalDistanceKm = state.totalDistanceKm + distKm,
                maxAltitudeReachedM = max(state.maxAltitudeReachedM, toNode.altitudeM),
                statusEffects = nextEffects,
                isMarching = false,
                marchProgress = 0f,
                logs = newLogs.take(40),
            )

            // Check lethal survival thresholds first
            val deathEnding = checkDeathConditions(updated, toNode)
            if (deathEnding != null) {
                return@update updated.copy(phase = GameScreenPhase.ENDING, ending = deathEnding)
            }

            // Check Victory at final node (柴胡山村)
            if (toNode.index == AoTaiRouteData.nodes.lastIndex) {
                val victoryEnding = buildVictoryEnding(updated)
                return@update updated.copy(phase = GameScreenPhase.ENDING, ending = victoryEnding)
            }

            // Otherwise maybe trigger landmark or random event
            val event = EventEngine.maybeGenerateEvent(updated, toNode)
            if (event != null) {
                updated = updated.copy(activeEvent = event)
            }
            updated
        }
    }

    fun campAndRest() {
        val state = _uiState.value
        if (state.isMarching || state.activeEvent != null || state.phase != GameScreenPhase.HIKING) return
        val node = AoTaiRouteData.getNode(state.currentNodeIndex)

        _uiState.update { current ->
            val hasTent = (current.inventory["alpine_tent"] ?: 0) > 0
            val hasBag = (current.inventory["down_bag"] ?: 0) > 0
            val hasPad = (current.inventory["sleeping_pad"] ?: 0) > 0
            val hasStove = (current.inventory["alpine_stove"] ?: 0) > 0
            val hasFilter = (current.inventory["water_filter"] ?: 0) > 0

            val sleepHours = if (node.canCamp) {
                // Sleep until next morning 06:30 if afternoon/evening, else rest 4h
                if (current.hourOfDay >= 14.0f) (24f - current.hourOfDay) + 6.5f else 5.0f
            } else {
                // Emergency exposed bivouac: shorter, dangerous!
                4.0f
            }

            val (nextDay, nextHour) = advanceClock(current.day, current.hourOfDay, sleepHours)
            val nextWeather = rollNextWeather(node, current.weather)
            val nightAmbient = computeAmbientTemp(node.altitudeM, current.weather, 2.0f)
            val morningAmbient = computeAmbientTemp(node.altitudeM, nextWeather, nextHour)

            // Auto-eat 1 ration if available for camp dinner
            val nextInv = current.inventory.toMutableMap()
            var dinnerHungerBonus = 0f
            val dinnerItem = listOf("hot_meal", "ration_biscuit", "dark_chocolate").firstOrNull { (nextInv[it] ?: 0) > 0 }
            if (dinnerItem != null) {
                val qty = (nextInv[dinnerItem] ?: 1) - 1
                if (qty <= 0) nextInv.remove(dinnerItem) else nextInv[dinnerItem] = qty
                dinnerHungerBonus = GearCatalogData.byId(dinnerItem)?.hungerRestore ?: 25f
            }

            val campWarmth = totalCampWarmth(current.inventory)
            val exposedPenalty = if (!node.canCamp) 3.8f else 0f
            val shelterAdequacy = campWarmth - exposedPenalty + (if (hasStove) 1.5f else 0f) - (node.windExposure * 1.4f)

            // Wetness drying with stove + tent
            val wetnessDelta = when {
                hasStove && hasTent -> -48f
                hasTent -> -22f
                !node.canCamp && (current.weather == WeatherType.COLD_RAIN || current.weather == WeatherType.BLIZZARD) -> +18f
                else -> -8f
            }
            val nextWetness = (current.wetness + wetnessDelta).coerceIn(0f, 100f)

            // Body temp overnight (faithful to cyberhiking: lacking tent/sleeping bag in subzero = lethal!)
            val nightColdGap = ((-nightAmbient) - shelterAdequacy * 2.1f).coerceAtLeast(0f)
            var tempDelta = if (hasTent && hasBag && nightColdGap < 2.5f) {
                +2.4f + (if (hasStove) 1.0f else 0f)
            } else {
                -(nightColdGap * 0.35f) - (if (!hasBag) 2.6f else 0f) - (if (!hasTent && !node.canCamp) 2.2f else 0f)
            }
            if (nextWetness > 55f) tempDelta -= 1.2f
            val nextBodyTemp = (current.bodyTempC + tempDelta).coerceIn(28.0f, 37.1f)

            // Stamina & Sanity recovery
            val staminaGain = when {
                node.canCamp && hasTent && hasBag -> 42f + (if (hasPad) 14f else 0f)
                node.canCamp -> 24f
                else -> 12f
            }
            val nextStamina = (current.stamina + staminaGain).coerceIn(0f, 100f)
            val hungerDrain = sleepHours * 1.9f
            val nextHunger = (current.hunger - hungerDrain + dinnerHungerBonus).coerceIn(0f, 100f)

            var sanDelta = if (node.canCamp && hasTent) 16f else -10f
            if (!node.hasWater && !hasStove) sanDelta -= 6f
            if (node.hasWater && !hasFilter && Random.nextFloat() < 0.25f) {
                sanDelta -= 6f
            }
            val nextSanity = (current.sanity + sanDelta).coerceIn(0f, 100f)

            val nextEffects = current.statusEffects.toMutableSet()
            updateDerivedStatuses(nextEffects, nextBodyTemp, nextStamina, nextSanity)

            val logMsg = buildString {
                if (node.canCamp) {
                    append("在【${node.name}】扎营休整${"%.1f".format(sleepHours)}h。")
                } else {
                    append("在无遮蔽的【${node.name}】强行原地迫降避险${"%.1f".format(sleepHours)}h！")
                }
                if (hasStove && hasTent) append(" 炉头烧热水烘干装备，潮湿大幅下降。")
                if (!hasBag || !hasTent) append(" 宿营装备严重不足，寒夜刺骨难眠！")
                if (dinnerItem != null) append(" 消耗1份口粮补充热量。") else append(" 已无口粮进食，饥肠辘辘。")
            }

            val updated = current.copy(
                day = nextDay,
                hourOfDay = nextHour,
                weather = nextWeather,
                ambientTempC = morningAmbient,
                inventory = nextInv,
                bodyTempC = nextBodyTemp,
                stamina = nextStamina,
                hunger = nextHunger,
                sanity = nextSanity,
                wetness = nextWetness,
                statusEffects = nextEffects,
                isCamping = true,
                logs = (listOf(makeLog(nextDay, nextHour, node.name, logMsg, isWarning = nextBodyTemp < 34.5f || !node.canCamp)) + current.logs).take(40),
            )

            val deathEnding = checkDeathConditions(updated, node)
            if (deathEnding != null) {
                updated.copy(phase = GameScreenPhase.ENDING, ending = deathEnding)
            } else {
                updated
            }
        }
    }

    fun useConsumable(itemId: String) {
        val item = GearCatalogData.byId(itemId) ?: return
        if (!item.isConsumable) return

        _uiState.update { state ->
            val qty = state.inventory[itemId] ?: 0
            if (qty <= 0) return@update state
            val node = AoTaiRouteData.getNode(state.currentNodeIndex)

            val nextInv = state.inventory.toMutableMap()
            if (qty == 1) nextInv.remove(itemId) else nextInv[itemId] = qty - 1

            val nextBodyTemp = (state.bodyTempC + item.bodyTempRestore).coerceIn(28.0f, 37.2f)
            val nextStamina = (state.stamina + item.staminaRestore).coerceIn(0f, 100f)
            val nextHunger = (state.hunger + item.hungerRestore).coerceIn(0f, 100f)
            val nextSanity = (state.sanity + item.sanityRestore).coerceIn(0f, 100f)
            val nextWetness = (state.wetness - item.wetnessReduce).coerceIn(0f, 100f)

            val nextEffects = state.statusEffects.toMutableSet()
            if (item.curesInjury) nextEffects.remove(StatusEffect.ANKLE_SPRAIN)
            if (item.curesAltitudeSickness) nextEffects.remove(StatusEffect.ALTITUDE_SICKNESS)
            updateDerivedStatuses(nextEffects, nextBodyTemp, nextStamina, nextSanity)

            val msg = "使用了【${item.name}】：体温${"%.1f".format(nextBodyTemp)}℃ | 体能${nextStamina.toInt()} | 饱腹${nextHunger.toInt()} | 理智${nextSanity.toInt()}。"
            state.copy(
                inventory = nextInv,
                bodyTempC = nextBodyTemp,
                stamina = nextStamina,
                hunger = nextHunger,
                sanity = nextSanity,
                wetness = nextWetness,
                statusEffects = nextEffects,
                logs = (listOf(makeLog(state.day, state.hourOfDay, node.name, msg, isHighlight = itemId == "heat_patch")) + state.logs).take(40),
            )
        }
    }

    fun chooseSafeRetreat() {
        val state = _uiState.value
        val node = AoTaiRouteData.getNode(state.currentNodeIndex)
        if (!node.canRetreat) return

        val summary = EndingSummary(
            type = EndingType.SAFE_RETREAT,
            title = "敬畏自然 · 安全下撤",
            subtitle = "于【${node.name}】理智放弃穿越，顺山谷平安返程",
            epilogue = "真正顶级的登山者不是拿命赌运气的狂徒，而是懂得在风雪与极限面前止损的清醒者。山永远在那里，活着走下山才是穿越唯一的胜利。",
            survivalRating = "A · 清醒生还",
            daysElapsed = state.day,
            maxAltitudeM = state.maxAltitudeReachedM,
            totalDistanceKm = state.totalDistanceKm,
            cyberKarma = state.cyberKarma + 10,
            yuanshanState = state.yuanshanQuest,
            finalNodeName = node.name,
        )
        _uiState.update { it.copy(phase = GameScreenPhase.ENDING, ending = summary) }
    }

    fun resolveEventChoice(choiceId: String) {
        val state = _uiState.value
        val event = state.activeEvent ?: return
        val node = AoTaiRouteData.getNode(state.currentNodeIndex)

        _uiState.update { current ->
            var bodyTemp = current.bodyTempC
            var stamina = current.stamina
            var hunger = current.hunger
            var sanity = current.sanity
            var wetness = current.wetness
            var karma = current.cyberKarma
            var day = current.day
            var hour = current.hourOfDay
            var yuanshan = current.yuanshanQuest
            var visitedMemorial = current.visitedMemorial
            var ateNoodles = current.ateDayehaiNoodles
            val inv = current.inventory.toMutableMap()
            val effects = current.statusEffects.toMutableSet()
            var logText = ""
            var isWarn = false
            var isHi = false

            when (choiceId) {
                "yuanshan_give_5" -> {
                    consumeFoods(inv, 5)
                    yuanshan = YuanshanQuestState.GAVE_FULL_FOOD
                    karma += 30
                    sanity = (sanity + 12f).coerceAtMost(100f)
                    logText = "你毫不犹豫留下5份珍贵口粮塞进远山怀里，郑重承诺一定活着赶到大爷海呼叫救援！赛博功德+30。"
                    isHi = true
                }
                "yuanshan_give_1" -> {
                    consumeFoods(inv, 1)
                    yuanshan = YuanshanQuestState.GAVE_PARTIAL
                    karma += 8
                    sanity = (sanity - 5f).coerceAtLeast(0f)
                    logText = "你分给远山1份口粮后继续赶路，身后风雪越来越大，你不敢回头看那块孤零零的反光毯……"
                }
                "yuanshan_ignore" -> {
                    yuanshan = YuanshanQuestState.IGNORED
                    karma -= 20
                    sanity = (sanity - 18f).coerceAtLeast(0f)
                    logText = "你咬牙转过身冲进风雪，耳边似乎一直回响着那声微弱的呼救。理智大幅下降。"
                    isWarn = true
                }
                "memorial_mourn" -> {
                    visitedMemorial = true
                    val t = advanceClock(day, hour, 0.5f)
                    day = t.first; hour = t.second
                    bodyTemp -= 0.3f
                    karma += 15
                    sanity = (sanity + 12f).coerceAtMost(100f)
                    logText = "你在飞机梁纪念碑前肃立默哀并码好松动石块，内心反而沉静坚定。赛博功德+15，理智+12。"
                    isHi = true
                }
                "memorial_pass" -> {
                    visitedMemorial = true
                    sanity = (sanity - 3f).coerceAtLeast(0f)
                    logText = "你向石碑深深鞠了一躬，抓紧时间跨过漫长石海。"
                }
                "dayehai_noodles" -> {
                    ateNoodles = true
                    hunger = (hunger + 55f).coerceAtMost(100f)
                    bodyTemp = max(bodyTemp, 37.0f)
                    sanity = (sanity + 25f).coerceAtMost(100f)
                    wetness = (wetness - 45f).coerceAtLeast(0f)
                    stamina = (stamina + 25f).coerceAtMost(100f)
                    if (yuanshan == YuanshanQuestState.GAVE_FULL_FOOD) {
                        yuanshan = YuanshanQuestState.RESCUED
                        karma += 40
                        logText = "紧急电台成功接通救援队！山地小队正火速奔赴南天门营救远山。一碗热腾腾的番茄鸡蛋面让你热泪盈眶！"
                    } else {
                        logText = "在大爷海石屋吃下一大碗热气腾腾的鸡蛋面，冰冷的四肢终于恢复了知觉！"
                    }
                    isHi = true
                }
                "dayehai_rest_only" -> {
                    ateNoodles = true
                    stamina = (stamina + 10f).coerceAtMost(100f)
                    if (yuanshan == YuanshanQuestState.GAVE_FULL_FOOD) {
                        yuanshan = YuanshanQuestState.RESCUED
                        karma += 40
                        logText = "你匆匆托管理员用应急电台呼叫了救援队去救远山，随即整装向3767米拔仙台发起最后冲刺！"
                        isHi = true
                    } else {
                        logText = "你在冰湖畔深吸一口冷冽空气，向拔仙台发起最后冲顶！"
                    }
                }
                "fog_use_gps" -> {
                    stamina = (stamina - 4f).coerceAtLeast(0f)
                    sanity = (sanity + 4f).coerceAtMost(100f)
                    logText = "卫星GPS屏幕精准标出主脊轨迹，你避开了左侧百米断崖，稳稳回到正途！"
                    isHi = true
                }
                "fog_wait" -> {
                    val t = advanceClock(day, hour, 1.5f)
                    day = t.first; hour = t.second
                    bodyTemp -= 0.9f
                    wetness = (wetness + 8f).coerceAtMost(100f)
                    logText = "你在背风巨石后抱膝熬过1.5小时，风吹散一角浓雾后终于辨认出玛尼堆路标。"
                }
                "fog_gamble" -> {
                    val lucky = Random.nextFloat() < (0.35f + karma * 0.005f)
                    if (lucky) {
                        stamina = (stamina - 10f).coerceAtLeast(0f)
                        logText = "凭借老道方向感，你竟然误打误撞摸回了主线红布条！"
                    } else {
                        val t = advanceClock(day, hour, 2.0f)
                        day = t.first; hour = t.second
                        stamina = (stamina - 22f).coerceAtLeast(0f)
                        sanity = (sanity - 14f).coerceAtLeast(0f)
                        bodyTemp -= 1.2f
                        logText = "在石海浓雾中足足绕了两个小时死圈才艰难找回路线，体能与理智剧烈损耗！"
                        isWarn = true
                    }
                }
                "slip_poles" -> {
                    stamina = (stamina - 6f).coerceAtLeast(0f)
                    logText = "碳纤维双杖稳稳卡住花岗岩缝隙，险之又险地拉住了下坠势头！"
                }
                "slip_drop_roll" -> {
                    stamina = (stamina - 14f).coerceAtLeast(0f)
                    if (Random.nextFloat() < 0.65f) {
                        effects.add(StatusEffect.ANKLE_SPRAIN)
                        logText = "虽勉强抱住巨石没有滑坠，但右脚脚踝剧痛肿起【脚踝扭伤】，急需医疗包处理！"
                        isWarn = true
                    } else {
                        logText = "你顺势翻滚卸力，只擦破了些护膝，有惊无险！"
                    }
                }
                "takin_detour" -> {
                    val t = advanceClock(day, hour, 1.0f)
                    day = t.first; hour = t.second
                    stamina = (stamina - 12f).coerceAtLeast(0f)
                    karma += 6
                    logText = "你安静地从下风向绕过羚牛领地，与秦岭生灵互不惊扰。赛博功德+6。"
                }
                "takin_freeze" -> {
                    val t = advanceClock(day, hour, 0.5f)
                    day = t.first; hour = t.second
                    sanity = (sanity - 6f).coerceAtLeast(0f)
                    if (Random.nextFloat() < 0.25f) {
                        stamina = (stamina - 18f).coerceAtLeast(0f)
                        effects.add(StatusEffect.ANKLE_SPRAIN)
                        logText = "领头公牛突然低头冲刺了几步！你连滚带爬闪入石缝躲过一劫，脚踝扭伤！"
                        isWarn = true
                    } else {
                        logText = "屏息对峙十余分钟后，金毛羚牛打了个响鼻，缓缓转身没入迷雾林中。"
                    }
                }
                "storm_crouch" -> {
                    val t = advanceClock(day, hour, 1.0f)
                    day = t.first; hour = t.second
                    bodyTemp -= 0.7f
                    wetness = (wetness + 10f).coerceAtMost(100f)
                    logText = "你果断丢开金属杖蹲伏在低洼背风处，闪电劈在百米外山峰上，惊心动魄但安然无恙。"
                }
                "storm_push" -> {
                    val hasShell = (inv["gtx_shell"] ?: 0) > 0
                    stamina = (stamina - if (hasShell) 14f else 22f).coerceAtLeast(0f)
                    wetness = (wetness + if (hasShell) 10f else 28f).coerceAtMost(100f)
                    bodyTemp -= if (hasShell) 0.5f else 1.5f
                    logText = if (hasShell) "硬壳冲锋衣扛住了冰雹冲击，你顶着阵风迅速冲出了雷暴脊线！" else "冰雹与冻雨瞬间浇透衣领，体温骤降！"
                    isWarn = !hasShell
                }
                "trash_collect" -> {
                    stamina = (stamina - 4f).coerceAtLeast(0f)
                    karma += 12
                    if (Random.nextFloat() < 0.35f) {
                        inv["dark_chocolate"] = (inv["dark_chocolate"] ?: 0) + 1
                        logText = "你顺手清理了山脊垃圾装入外挂袋（赛博功德+12），竟在石缝下捡到一块完好未拆封的能量巧克力！"
                    } else {
                        logText = "你将遗弃气罐与垃圾打包带走，留给秦岭一片洁净。赛博功德+12。"
                    }
                    isHi = true
                }
                "trash_ignore" -> {
                    logText = "你叹了口气，掂量着沉重背包继续赶路。"
                }
                "hiker_share" -> {
                    consumeFoods(inv, 1)
                    inv["heat_patch"] = (inv["heat_patch"] ?: 0) + 1
                    karma += 15
                    sanity = (sanity + 10f).coerceAtMost(100f)
                    logText = "你递给对方一份高能补给，对方感激不已，塞给你1片应急暖身贴。赛博功德+15！"
                    isHi = true
                }
                "hiker_advise" -> {
                    karma += 4
                    logText = "你帮他标注了最近的安全营地与下撤垭口，叮嘱他切莫强撑。"
                }
            }

            updateDerivedStatuses(effects, bodyTemp, stamina, sanity)
            val updated = current.copy(
                day = day,
                hourOfDay = hour,
                bodyTempC = bodyTemp.coerceIn(28.0f, 37.2f),
                stamina = stamina.coerceIn(0f, 100f),
                hunger = hunger.coerceIn(0f, 100f),
                sanity = sanity.coerceIn(0f, 100f),
                wetness = wetness.coerceIn(0f, 100f),
                cyberKarma = karma,
                inventory = inv,
                statusEffects = effects,
                yuanshanQuest = yuanshan,
                visitedMemorial = visitedMemorial,
                ateDayehaiNoodles = ateNoodles,
                activeEvent = null,
                logs = (listOf(makeLog(day, hour, node.name, logText, isWarning = isWarn, isHighlight = isHi)) + current.logs).take(40),
            )

            val deathEnding = checkDeathConditions(updated, node)
            if (deathEnding != null) {
                updated.copy(phase = GameScreenPhase.ENDING, ending = deathEnding)
            } else {
                updated
            }
        }
    }

    private fun consumeFoods(inv: MutableMap<String, Int>, count: Int) {
        var remaining = count
        val priority = listOf("ration_biscuit", "dark_chocolate", "hot_meal")
        for (id in priority) {
            if (remaining <= 0) break
            val have = inv[id] ?: 0
            if (have > 0) {
                val take = min(have, remaining)
                val left = have - take
                if (left <= 0) inv.remove(id) else inv[id] = left
                remaining -= take
            }
        }
    }

    private fun computeAmbientTemp(altitudeM: Int, weather: WeatherType, hourOfDay: Float): Float {
        // Qinling lapse rate: ~6.5°C per 1000m elevation
        val baseAt1500m = 14.5f
        val altDrop = ((altitudeM - 1500f).coerceAtLeast(0f) / 1000f) * 6.5f
        val diurnal = when {
            hourOfDay in 11f..15.5f -> 2.5f
            hourOfDay in 6f..11f || hourOfDay in 15.5f..19f -> 0f
            else -> -7.5f // freezing mountain night
        }
        return baseAt1500m - altDrop + weather.tempDelta + diurnal
    }

    private fun rollNextWeather(node: RouteNode, prev: WeatherType): WeatherType {
        // High altitude ridges (>3200m) are notorious for rapid Qinling weather shifts
        val highFactor = if (node.altitudeM >= 3350) 1.35f else if (node.altitudeM >= 2900) 1.0f else 0.55f
        val roll = Random.nextFloat()
        return when {
            roll < 0.24f / highFactor -> WeatherType.CLEAR
            roll < 0.42f -> WeatherType.CLOUD_SEA
            roll < 0.60f -> WeatherType.DENSE_FOG
            roll < 0.74f -> WeatherType.COLD_RAIN
            roll < 0.88f -> WeatherType.GALE_WIND
            else -> if (node.altitudeM >= 2850) WeatherType.BLIZZARD else WeatherType.COLD_RAIN
        }.let { rolled ->
            // Gentle persistence bias so weather transitions feel natural
            if (Random.nextFloat() < 0.28f) prev else rolled
        }
    }

    private fun advanceClock(day: Int, hour: Float, addHours: Float): Pair<Int, Float> {
        var nextHour = hour + addHours
        var nextDay = day
        while (nextHour >= 24f) {
            nextHour -= 24f
            nextDay += 1
        }
        return nextDay to nextHour
    }

    private fun totalThermalInsulation(inv: Map<String, Int>): Float =
        inv.entries.sumOf { (id, qty) ->
            val item = GearCatalogData.byId(id)
            if (item != null && !item.isConsumable && qty > 0) item.thermalInsulation.toDouble() else 0.0
        }.toFloat()

    private fun totalWaterproof(inv: Map<String, Int>): Float =
        inv.entries.sumOf { (id, qty) ->
            val item = GearCatalogData.byId(id)
            if (item != null && !item.isConsumable && qty > 0) item.waterproofRating.toDouble() else 0.0
        }.toFloat()

    private fun totalCampWarmth(inv: Map<String, Int>): Float =
        inv.entries.sumOf { (id, qty) ->
            val item = GearCatalogData.byId(id)
            if (item != null && !item.isConsumable && qty > 0) item.campWarmthBonus.toDouble() else 0.0
        }.toFloat()

    private fun totalStaminaSaving(inv: Map<String, Int>): Float =
        inv.entries.sumOf { (id, qty) ->
            val item = GearCatalogData.byId(id)
            if (item != null && !item.isConsumable && qty > 0) item.staminaSavingRatio.toDouble() else 0.0
        }.toFloat()

    private fun updateDerivedStatuses(
        effects: MutableSet<StatusEffect>,
        bodyTemp: Float,
        stamina: Float,
        sanity: Float,
    ) {
        effects.remove(StatusEffect.MILD_HYPOTHERMIA)
        effects.remove(StatusEffect.SEVERE_HYPOTHERMIA)
        when {
            bodyTemp <= 32.5f -> effects.add(StatusEffect.SEVERE_HYPOTHERMIA)
            bodyTemp <= 34.8f -> effects.add(StatusEffect.MILD_HYPOTHERMIA)
        }
        if (stamina <= 15f) effects.add(StatusEffect.EXHAUSTION) else effects.remove(StatusEffect.EXHAUSTION)
        if (sanity <= 20f) effects.add(StatusEffect.HALLUCINATION) else effects.remove(StatusEffect.HALLUCINATION)
    }

    private fun checkDeathConditions(state: GameUiState, node: RouteNode): EndingSummary? {
        return when {
            state.bodyTempC <= 30.0f -> EndingSummary(
                type = EndingType.DEATH_HYPOTHERMIA,
                title = "失温长眠 · 秦岭风雪",
                subtitle = "核心体温跌破 30.0℃ · 倒在【${node.name}】(${node.altitudeM}m)",
                epilogue = "剧烈寒战逐渐停止，你竟然觉得周身开始发暖，甚至想脱掉沉重的冲锋衣睡一觉——这是重度失温最后的致命幻觉。鳌太线从不原谅轻视风雪与潮湿的人。",
                survivalRating = "D · 失温遇难",
                daysElapsed = state.day,
                maxAltitudeM = state.maxAltitudeReachedM,
                totalDistanceKm = state.totalDistanceKm,
                cyberKarma = state.cyberKarma,
                yuanshanState = state.yuanshanQuest,
                finalNodeName = node.name,
            )
            state.stamina <= 0f -> EndingSummary(
                type = EndingType.DEATH_EXHAUSTION,
                title = "体能枯竭 · 困守龙脊",
                subtitle = "体力彻底归零 · 失足跌倒于【${node.name}】(${node.altitudeM}m)",
                epilogue = "超负荷的背负与连绵石海榨干了最后一点肌糖原，双腿如灌铅般再也迈不动半步。风雪迅速掩埋了脚印，手机早已彻底关机。",
                survivalRating = "D · 力竭遇难",
                daysElapsed = state.day,
                maxAltitudeM = state.maxAltitudeReachedM,
                totalDistanceKm = state.totalDistanceKm,
                cyberKarma = state.cyberKarma,
                yuanshanState = state.yuanshanQuest,
                finalNodeName = node.name,
            )
            state.hunger <= 0f -> EndingSummary(
                type = EndingType.DEATH_STARVATION,
                title = "饥寒交迫 · 能量耗尽",
                subtitle = "饱腹感归零 · 衰竭于【${node.name}】(${node.altitudeM}m)",
                epilogue = "断粮后的高海拔寒风像抽水机一样抽空了身体最后一丝热量，眼前的灰白石海逐渐化作一片漆黑。",
                survivalRating = "D · 断粮遇难",
                daysElapsed = state.day,
                maxAltitudeM = state.maxAltitudeReachedM,
                totalDistanceKm = state.totalDistanceKm,
                cyberKarma = state.cyberKarma,
                yuanshanState = state.yuanshanQuest,
                finalNodeName = node.name,
            )
            state.sanity <= 0f -> EndingSummary(
                type = EndingType.DEATH_SANITY,
                title = "意志崩塌 · 迷失石海",
                subtitle = "精神理智归零 · 在【${node.name}】偏离主脊",
                epilogue = "连日白雾、狂风啸叫与孤独彻底击穿了心理防线。你听见浓雾深处仿佛有人在喊你的名字，跟着幻听一步步走下了悬崖……",
                survivalRating = "D · 精神崩溃",
                daysElapsed = state.day,
                maxAltitudeM = state.maxAltitudeReachedM,
                totalDistanceKm = state.totalDistanceKm,
                cyberKarma = state.cyberKarma,
                yuanshanState = state.yuanshanQuest,
                finalNodeName = node.name,
            )
            else -> null
        }
    }

    private fun buildVictoryEnding(state: GameUiState): EndingSummary {
        val rescued = state.yuanshanQuest == YuanshanQuestState.RESCUED
        return if (rescued) {
            EndingSummary(
                type = EndingType.VICTORY_HERO_RESCUE,
                title = "孤勇仁心 · 传奇大穿越",
                subtitle = "登顶拔仙台3767m · 并成功救出失联驴友「远山」",
                epilogue = "你不仅以惊人的克制与专业素养走完了危机四伏的鳌太全线，更在南天门垭口分出了保命口粮并在大爷海成功唤来救援队！「远山」已平安脱险，家属执意送上5万元酬谢，你笑着婉拒，只留下一句：敬畏自然，平安回家。",
                survivalRating = "SSS · 龙脊传奇",
                daysElapsed = state.day,
                maxAltitudeM = state.maxAltitudeReachedM,
                totalDistanceKm = state.totalDistanceKm,
                cyberKarma = state.cyberKarma,
                yuanshanState = state.yuanshanQuest,
                finalNodeName = "柴胡山村",
            )
        } else {
            EndingSummary(
                type = EndingType.VICTORY_CLASSIC,
                title = "登顶拔仙台 · 穿越生还",
                subtitle = "历时${state.day}天完成秦岭中华龙脊大穿越",
                epilogue = "从塘口村到3767米拔仙台，再到人间烟火的柴胡山村，你在极端风雪与失温边缘一次次做出了冷静克制的决策。愿这份赛博穿越的震撼化作对真实大自然的永久敬畏。",
                survivalRating = if (state.cyberKarma >= 25) "S · 功德圆满" else "A+ · 穿越生还",
                daysElapsed = state.day,
                maxAltitudeM = state.maxAltitudeReachedM,
                totalDistanceKm = state.totalDistanceKm,
                cyberKarma = state.cyberKarma,
                yuanshanState = state.yuanshanQuest,
                finalNodeName = "柴胡山村",
            )
        }
    }

    private fun makeLog(
        day: Int,
        hour: Float,
        nodeName: String,
        message: String,
        isWarning: Boolean = false,
        isHighlight: Boolean = false,
    ): ExpeditionLogEntry {
        val h = hour.toInt().coerceIn(0, 23)
        val m = ((hour - h) * 60).toInt().coerceIn(0, 59)
        return ExpeditionLogEntry(
            id = logCounter++,
            day = day,
            timeLabel = "D$day %02d:%02d".format(h, m),
            nodeName = nodeName,
            message = message,
            isWarning = isWarning,
            isHighlight = isHighlight,
        )
    }
}
