package com.example.game.data

import com.example.game.model.BiomeType
import com.example.game.model.EventChoice
import com.example.game.model.GameEvent
import com.example.game.model.GameUiState
import com.example.game.model.RouteNode
import com.example.game.model.WeatherType
import com.example.game.model.YuanshanQuestState
import kotlin.random.Random

object EventEngine {

    fun maybeGenerateEvent(state: GameUiState, node: RouteNode): GameEvent? {
        // 1. Landmark Mandatory/Signature Events (faithful to cyberhiking.com)
        if (node.index == 11 && state.yuanshanQuest == YuanshanQuestState.NOT_MET) {
            return createYuanshanEvent(state)
        }
        if (node.index == 9 && !state.visitedMemorial) {
            return createMemorialEvent()
        }
        if (node.index == 17 && !state.ateDayehaiNoodles) {
            return createDayehaiStationEvent(state)
        }

        // 2. Dynamic Environment & Encounter Events (~48% trigger chance per advance)
        if (node.index == 0 || node.index == AoTaiRouteData.nodes.lastIndex) return null
        if (Random.nextFloat() > 0.50f) return null

        val candidates = mutableListOf<() -> GameEvent>()

        // Whiteout / Fog getting lost event
        if (state.weather == WeatherType.DENSE_FOG || state.weather == WeatherType.BLIZZARD) {
            candidates.add { createFogLostEvent(state) }
        }
        // Lightning & static at 万仙阵 / 雷公庙 / high exposed ridges
        if (node.biome == BiomeType.CAIRN_FIELD || node.altitudeM >= 3500) {
            candidates.add { createRidgeStormEvent(state) }
        }
        // Black ice boulder slip in stone sea / knife ridge
        if (node.biome == BiomeType.BOULDER_SEA || node.biome == BiomeType.KNIFE_RIDGE || node.biome == BiomeType.PYRAMID_PEAKS) {
            candidates.add { createBlackIceSlipEvent(state) }
        }
        // Qinling Takin (羚牛) wildlife encounter in meadows/forests/passes
        if (node.biome == BiomeType.LARCH_FOREST || node.biome == BiomeType.ALPINE_MEADOW || node.biome == BiomeType.BONSAI_MEADOW || node.biome == BiomeType.ALPINE_PASS) {
            candidates.add { createTakinEncounterEvent() }
        }
        // Trail trash / Cyber Karma event
        candidates.add { createTrailTrashEvent() }
        // Struggling fellow hiker asking for help
        if (node.index in 3..15) {
            candidates.add { createStrugglingHikerEvent(state) }
        }

        return candidates.random().invoke()
    }

    private fun createYuanshanEvent(state: GameUiState): GameEvent {
        val totalFoodCount = countFoodRations(state)
        return GameEvent(
            id = "yuanshan_rescue",
            title = "南天门石壁下 · 失联者「远山」",
            tag = "关键支线",
            isUrgent = true,
            narrative = "你在南天门垭口偏僻的背风石壁下发现了一张破损的铝箔求生毯。里面蜷缩着一名冻得嘴唇发紫的年轻男子——正是塘口村寻人启事上失联一周的「远山」！他右腿疑似骨折无法行走，断粮已两天，微弱地向你伸出手：「兄弟……求你留点吃的，帮我到大爷海叫救援队……」",
            choices = listOf(
                EventChoice(
                    id = "yuanshan_give_5",
                    title = "留下5份口粮并承诺到大爷海呼叫救援",
                    hint = "消耗5份食物 · 远山可撑到救援到来 · 赛博功德+30 · 解锁真结局线",
                    enabled = totalFoodCount >= 5,
                    disabledReason = if (totalFoodCount < 5) "背包食物不足5份（当前${totalFoodCount}份）" else null,
                ),
                EventChoice(
                    id = "yuanshan_give_1",
                    title = "只分给他1份口粮与暖贴，劝他坚持",
                    hint = "消耗1份食物 · 赛博功德+8 · 但难以撑过严寒长夜",
                    enabled = totalFoodCount >= 1,
                    disabledReason = if (totalFoodCount < 1) "背包已无任何食物" else null,
                ),
                EventChoice(
                    id = "yuanshan_ignore",
                    title = "自身难保，避开视线加快脚步离开",
                    hint = "不消耗物资 · 理智-18 · 赛博功德-20",
                ),
            ),
        )
    }

    private fun createMemorialEvent(): GameEvent {
        return GameEvent(
            id = "feijiliang_memorial",
            title = "飞机梁 · 山难纪念碑",
            tag = "鳌太地标",
            narrative = "狂风卷着碎雪掠过花岗岩巨石海。一块简朴的石碑静静伫立在风口，上面刻着数位永远留在这片龙脊上的山友名字。碑前压着几根风化的登山杖与褪色经幡。",
            choices = listOf(
                EventChoice(
                    id = "memorial_mourn",
                    title = "驻足三分钟默哀，并整理散落石块",
                    hint = "耗时0.5h · 体温微降 · 赛博功德+15 · 理智+12（心怀敬畏）",
                ),
                EventChoice(
                    id = "memorial_pass",
                    title = "心中默念平安，抓紧时间继续赶路",
                    hint = "无额外耗时 · 理智-3",
                ),
            ),
        )
    }

    private fun createDayehaiStationEvent(state: GameUiState): GameEvent {
        val canCallRescue = state.yuanshanQuest == YuanshanQuestState.GAVE_FULL_FOOD
        val extraText = if (canCallRescue) {
            "\n\n你冲进石屋第一时间抓起应急电台，向太白山救援队准确报出了南天门垭口「远山」的坐标与伤情！救援队已立即出动直升机与山地小队！"
        } else ""
        return GameEvent(
            id = "dayehai_station",
            title = "大爷海接待站 · 人间烟火",
            tag = "核心地标",
            narrative = "历经风雪终于抵达3590米冰斗湖畔！石屋里炉火正旺，管理员正煮着热气腾腾的番茄鸡蛋挂面。窗外冰湖泛着冷冽蓝光，拔仙台就在眼前不远处。$extraText",
            choices = listOf(
                EventChoice(
                    id = "dayehai_noodles",
                    title = if (canCallRescue) "确认救援出动，并吃一碗热鸡蛋面（免费犒劳）" else "买一碗热鸡蛋面并烤火烘干衣物",
                    hint = "饱腹+55 · 体温回升至37℃ · 理智+25 · 潮湿-45%",
                ),
                EventChoice(
                    id = "dayehai_rest_only",
                    title = "只在屋外背风处稍作喘息，准备冲顶拔仙台",
                    hint = "体能+10 · 保留节奏直接冲顶",
                ),
            ),
        )
    }

    private fun createFogLostEvent(state: GameUiState): GameEvent {
        val hasGps = (state.inventory["handheld_gps"] ?: 0) > 0
        return GameEvent(
            id = "fog_lost",
            title = "白化迷途 · 找不到路标玛尼堆",
            tag = "高危突发",
            isUrgent = true,
            narrative = "乳白色浓雾瞬间吞没四周，能见度不足十米。脚下全是长得一模一样的花岗岩乱石，刚才还能隐约看见的红布条彻底消失了。",
            choices = listOf(
                EventChoice(
                    id = "fog_use_gps",
                    title = "开启手持卫星GPS核对等高线轨迹",
                    hint = "安全找回主脊线 · 仅消耗少量体能 · 理智+4",
                    enabled = hasGps,
                    disabledReason = if (!hasGps) "未携带手持卫星GPS导航仪" else null,
                ),
                EventChoice(
                    id = "fog_wait",
                    title = "原地背风蜷缩等待浓雾稍散再辨认",
                    hint = "耗时1.5h · 体温下降 · 避免走错悬崖方向",
                ),
                EventChoice(
                    id = "fog_gamble",
                    title = "凭直觉顺着山脊高点强行摸索前行",
                    hint = "高风险：可能绕远路消耗大量体能与理智",
                ),
            ),
        )
    }

    private fun createBlackIceSlipEvent(state: GameUiState): GameEvent {
        val hasPoles = (state.inventory["trekking_poles"] ?: 0) > 0
        return GameEvent(
            id = "black_ice_slip",
            title = "石海暗冰 · 脚下巨石突然松动",
            tag = "地形险情",
            isUrgent = true,
            narrative = "你一脚踩在覆着薄霜的斜坡花岗岩上，石块猛地向侧下方滑移，重心瞬间失控！",
            choices = listOf(
                EventChoice(
                    id = "slip_poles",
                    title = "双杖猛插入石缝死死撑住身体",
                    hint = "依靠碳纤维登山杖化险为夷 · 仅耗体能6点",
                    enabled = hasPoles,
                    disabledReason = if (!hasPoles) "未装备登山杖" else null,
                ),
                EventChoice(
                    id = "slip_drop_roll",
                    title = "顺势压低重心抱住前方岩石缓冲",
                    hint = "大概率擦伤或扭伤脚踝 · 体能-14",
                ),
            ),
        )
    }

    private fun createTakinEncounterEvent(): GameEvent {
        return GameEvent(
            id = "takin_encounter",
            title = "秦岭神兽 · 遭遇成年羚牛群",
            tag = "野生动物",
            narrative = "前方五十米的冷杉坡上，一头体型如卡车般壮硕的金毛秦岭羚牛正低着头死死盯着你，鼻孔喷出白气。它是秦岭山林中最具攻击性的大型猛兽。",
            choices = listOf(
                EventChoice(
                    id = "takin_detour",
                    title = "保持安静缓缓后撤，从下风向大圈绕行",
                    hint = "耗时1.0h · 体能-12 · 绝对安全且敬畏生灵（功德+6）",
                ),
                EventChoice(
                    id = "takin_freeze",
                    title = "原地静止低头避开眼神对视，等其自行离去",
                    hint = "耗时0.5h · 理智-6 · 较小概率受惊冲撞",
                ),
            ),
        )
    }

    private fun createRidgeStormEvent(state: GameUiState): GameEvent {
        val hasShell = (state.inventory["gtx_shell"] ?: 0) > 0
        return GameEvent(
            id = "ridge_storm",
            title = "龙脊静电 · 乌云压顶与阵风突袭",
            tag = "极端气象",
            isUrgent = true,
            narrative = "头顶浓黑积雨云低得仿佛伸手可触，你的头发因高空静电微微竖起，登山杖金属尖端发出轻微滋滋声，凛冽冰雹夹杂横风拍打而来！",
            choices = listOf(
                EventChoice(
                    id = "storm_crouch",
                    title = "远离金属物，迅速下切至低洼巨石后蹲伏避险",
                    hint = "耗时1.0h · 体温小降 · 避免雷击风险",
                ),
                EventChoice(
                    id = "storm_push",
                    title = if (hasShell) "拉紧冲锋衣风帽低姿快步冲过风口" else "硬顶冰雹狂奔通过危险脊线",
                    hint = if (hasShell) "体能-14 · 潮湿+10% · 快速脱离雷区" else "高风险：体能-20 · 潮湿+28% · 极易失温",
                ),
            ),
        )
    }

    private fun createTrailTrashEvent(): GameEvent {
        return GameEvent(
            id = "trail_trash",
            title = "无痕山林 · 路边遗弃的气罐与包装袋",
            tag = "赛博功德",
            narrative = "乱石缝里塞着前人遗弃的空扁气罐和几个被风吹得哗哗响的塑料袋，在一尘不染的高山净土中显得格外刺眼。",
            choices = listOf(
                EventChoice(
                    id = "trash_collect",
                    title = "顺手装进外挂袋带出山去",
                    hint = "体能-4 · 赛博功德+12 · 偶有意外发现未开封补给",
                ),
                EventChoice(
                    id = "trash_ignore",
                    title = "负重已满，顾不上清理直接离开",
                    hint = "无消耗",
                ),
            ),
        )
    }

    private fun createStrugglingHikerEvent(state: GameUiState): GameEvent {
        val hasChocolate = (state.inventory["dark_chocolate"] ?: 0) > 0
        val hasRation = (state.inventory["ration_biscuit"] ?: 0) > 0
        val hasAnySnack = hasChocolate || hasRation
        return GameEvent(
            id = "struggling_hiker",
            title = "偶遇轻装驴友 · 体力不支求助",
            tag = "人性抉择",
            narrative = "石坡旁坐着一名脸色苍白的年轻驴友，他低估了鳌太强度导致低血糖浑身发抖，颤声问你能不能匀一口糖或饼干给他。",
            choices = listOf(
                EventChoice(
                    id = "hiker_share",
                    title = "分给他一份巧克力或压缩饼干并分享路况",
                    hint = "消耗1份食物 · 赛博功德+15 · 理智+10 · 对方赠你1片暖身贴",
                    enabled = hasAnySnack,
                    disabledReason = if (!hasAnySnack) "背包没有巧克力或压缩饼干" else null,
                ),
                EventChoice(
                    id = "hiker_advise",
                    title = "婉拒物资请求，但帮他指明最近避风营地与下撤方向",
                    hint = "不消耗物资 · 赛博功德+4",
                ),
            ),
        )
    }

    fun countFoodRations(state: GameUiState): Int {
        val biscuits = state.inventory["ration_biscuit"] ?: 0
        val chocs = state.inventory["dark_chocolate"] ?: 0
        val meals = state.inventory["hot_meal"] ?: 0
        return biscuits + chocs + meals
    }
}
