package com.krealoop.loopsmith.data.repository



import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.google.gson.JsonObject
import com.krealoop.loopsmith.data.model.HomeFeed
import com.krealoop.loopsmith.data.model.HomeLayout
import com.krealoop.loopsmith.data.model.HomeSection
import com.krealoop.loopsmith.data.model.HomeTab
import com.krealoop.loopsmith.data.model.TemplateCard
import com.krealoop.loopsmith.data.model.TemplateCostStep
import com.krealoop.loopsmith.data.model.TemplateModel
import com.krealoop.loopsmith.data.network.ApiResult
import com.krealoop.loopsmith.data.network.ApiService
import com.krealoop.loopsmith.data.network.apiCall
import com.krealoop.loopsmith.data.network.model.EmptyBody
import com.krealoop.loopsmith.data.network.model.GetAiCategoryListRequest
import com.krealoop.loopsmith.data.network.model.GetAiCategoryListResponse
import com.krealoop.loopsmith.data.network.model.GetAiCategoryListResponseP0P0ItemP1Item
import com.krealoop.loopsmith.data.network.model.GetTemplateListRequest
import com.krealoop.loopsmith.data.network.model.UserReportRequest
import com.krealoop.loopsmith.data.network.requireOk

/**
 * Home page data: layout tab + category content.
 *
 * The division of labor between the two interfaces is consistent with VividCut:
 * - `/tdnstehvqsy` returns layout JSON, `bfiyxfjkuu` is the category tab (title + category type)
 * - `/plblgjnnliz` returns `btgflqpgtwu` groups by classification type, each group has display information `qawvkqqhony`
 * and template set `vhnkcqdgfqn`; the card content is in `lvqnqftzgbg` of the template set
 *
 * The field name is the name after obfuscation on the server side. The mapping is concentrated in [HomeParser]. You can use the real response to do single testing alone.
 */
class HomeRepository(
    private val api: ApiService,
) {

    suspend fun loadLayout(): ApiResult<HomeLayout> = apiCall {
        val response = api.getLayoutInfo(EmptyBody()).requireOk()
        val layout = HomeParser.parseLayout(response.tnvykmtxwho)
        layout
    }

    suspend fun reportTemplate(templateId: Long, type: Long, content: String): ApiResult<Unit> = apiCall {
        api.userReport(
            UserReportRequest(
                kwjgkzxeqjs = type,
                decbqfgdpdu = templateId.toString(),
                jtigqlpkozb = content,
            ),
        ).requireOk()
        Unit
    }

    suspend fun loadFeed(categoryType: Long): ApiResult<HomeFeed> = apiCall {
        val response = api.getAiCategoryList(
            GetAiCategoryListRequest(yhjwbqhckji = categoryType),
        ).requireOk()
        val feed = HomeParser.mapFeed(response)
        feed
    }

    /** Notice jump: request one template list type and return its first usable template. */
    suspend fun loadFirstTemplate(listType: Long): ApiResult<TemplateCard?> = apiCall {
        if (listType <= 0L) return@apiCall null
        val response = api.getTemplateList(
            GetTemplateListRequest(atwblwpgxpi = JsonPrimitive(listType)),
        ).requireOk()
        val data = response.tnvykmtxwho?.takeIf { it.isJsonObject }?.asJsonObject
            ?: return@apiCall null
        val templates = data.getAsJsonArray("vhnkcqdgfqn") ?: return@apiCall null
        val gson = Gson()
        templates.firstNotNullOfOrNull { element ->
            runCatching {
                gson.fromJson(element, GetAiCategoryListResponseP0P0ItemP1Item::class.java)
            }.getOrNull()?.let(HomeParser::mapTemplate)
        }
    }

}

/** Pure parsing logic of `/plblgjnnliz` + `/tdnstehvqsy` (no Android dependencies, can be tested directly). */
object HomeParser {

    fun mapFeed(response: GetAiCategoryListResponse): HomeFeed {
        val data = response.tnvykmtxwho
        val category = data?.ibaszaljcam
        val groups = data?.btgflqpgtwu.orEmpty().filterNotNull()
        var displayableListCount = 0
        val sections = groups.mapNotNull { group ->
                val display = group.qawvkqqhony
                val items = group.vhnkcqdgfqn
                    .filterNotNull()
                    .mapNotNull { it.toCard() }
                    .distinctBy { it.id }
                if (items.isEmpty()) return@mapNotNull null
                val rawStyle = (display?.jafzmmoifzr ?: 0L).toInt()
                val supportedStyle = rawStyle in 0..4
                if (supportedStyle) displayableListCount += 1
                HomeSection(
                    title = display?.yzshubayqrx.orEmpty(),
                    subtitle = display?.gxefjmoidhw.orEmpty(),
                    style = if (supportedStyle) rawStyle else 0,
                    listType = group.atwblwpgxpi,
                    coverImageUrl = display?.uqvdsvdlgmp.orEmpty(),
                    coverVideoUrl = display?.tbpennsyxdf.orEmpty(),
                    items = items,
                )
            }
        return HomeFeed(
            title = category?.qualtxksvfz.orEmpty(),
            sections = sections,
            pageStyle = (category?.otqbaqnnqdc ?: 0L).toInt().let {
                if (it == 1) 1 else 0
            },
            sourceListCount = groups.size,
            displayableListCount = displayableListCount,
        )
    }

    /**
     * Laying out JSON only uses a few fields:
     * `bfiyxfjkuu` (tab array), `wjzjmqfueg` (title), `pkbxbomlue` (category type),
     * `nizobbhzxrbvvw` (sort), `copobqqgdwqho` (selected by default).
     * When the structure does not match, return an empty layout. Category ids are not filled in locally.
     */
    fun parseLayout(element: JsonElement?): HomeLayout {
        val root = element?.takeIf { it.isJsonObject }?.asJsonObject ?: return HomeLayout.FALLBACK
        val array = root.getAsJsonArray(KEY_TABS) ?: return HomeLayout.FALLBACK

        val ordered = array.mapNotNull { child ->
            val obj = child?.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val type = obj.longOrNull(KEY_CATEGORY_TYPE)?.takeIf { it > 0L } ?: return@mapNotNull null
            val order = obj.longOrNull(KEY_ORDER) ?: 0L
            val title = obj.stringOrNull(KEY_TITLE).orEmpty().trim()
            val iconUrl = obj.tabIconUrl()
            order to HomeTab(title, type, iconUrl)
        }.sortedBy { it.first }.map { it.second }.distinctBy { it.categoryType }

        if (ordered.isEmpty()) return HomeLayout.FALLBACK

        val rawDefault = root.longOrNull(KEY_DEFAULT)?.toInt()
        val defaultIndex = when {
            rawDefault == null -> 0
            rawDefault in ordered.indices -> rawDefault
            else -> ordered.indexOfFirst { it.categoryType == rawDefault.toLong() }.coerceAtLeast(0)
        }
        return HomeLayout(tabs = ordered, defaultIndex = defaultIndex)
    }

    fun mapTemplate(item: GetAiCategoryListResponseP0P0ItemP1Item): TemplateCard? =
        item.toCard()

    /**
     * The layout schema currently does not document the tab icon key. Prefer explicit common
     * keys, then accept any URL-like value in the tab object. A blank result lets the UI fall
     * back to its local icon.
     */
    private fun JsonObject.tabIconUrl(): String {
        val explicit = listOf(
            "hscsztz", "icon", "icon_url", "iconUrl",
            "selected_icon", "selectedIcon", "unselected_icon", "unselectedIcon",
        )
        explicit.forEach { key ->
            val value = get(key)
            val text = when {
                value == null || value.isJsonNull -> ""
                value.isJsonPrimitive -> value.asString.trim()
                value.isJsonObject -> value.asJsonObject.entrySet()
                    .firstNotNullOfOrNull { (_, child) ->
                        child.takeIf { it.isJsonPrimitive }?.asString?.trim()
                            ?.takeIf { it.isNotBlank() }
                    }.orEmpty()
                else -> ""
            }
            if (text.isNotBlank()) return text
        }
        return entrySet().firstNotNullOfOrNull { (key, value) ->
            if (key == KEY_TABS) return@firstNotNullOfOrNull null
            val text = value.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
            text.takeIf {
                it.startsWith("http://", true) ||
                    it.startsWith("https://", true) ||
                    it.startsWith("data:image/", true)
            }
        }.orEmpty()
    }

    private fun GetAiCategoryListResponseP0P0ItemP1Item.toCard(): TemplateCard? {
        if (tyiuboihwuf <= 0L) return null
        val params = lvqnqftzgbg
        val coverImage = params?.sjvwqclpvbt.orEmpty()
        val coverVideo = params?.xikouybqkva.orEmpty()
        if (coverImage.isBlank() && coverVideo.isBlank()) return null
        val modelOptions = params?.qhzxzbadqlg.orEmpty().mapNotNull { model ->
            model ?: return@mapNotNull null
            TemplateModel(
                id = model.cxcehjjwgkg,
                name = model.kyjopqvnyyf.ifBlank { "Model" },
                description = model.twphamffmno,
                needsImage = model.erjnqtedoud.any { it?.jtdaathnypv == "prompt_image" },
            )
        }
        val costTable = olcchscugnk?.rqmovkefadr
        return TemplateCard(
            id = tyiuboihwuf,
            name = params?.ysajeevmcvj.orEmpty().ifBlank { "Template" },
            description = params?.bjshmotyadk.orEmpty(),
            coverImageUrl = coverImage,
            coverVideoUrl = coverVideo,
            credits = nhgbwunqnar.trim().toDoubleOrNull() ?: 0.0,
            durations = params?.qettventzpm.orEmpty(),
            ratios = params?.zylxdtdvhwh.orEmpty(),
            models = modelOptions.map { it.name },
            photoHints = params?.inlvtllchmb.orEmpty(),
            promptTexts = params?.uamwelsydai.orEmpty(),
            promptParams = params?.asfaseczsbq.orEmpty(),
            counts = params?.bobwgubctkz.orEmpty(),
            modelOptions = modelOptions,
            randomModel = jxoskxletnt != 0L,
            buttonText = params?.kevdwnxupll.orEmpty(),
            pageTitle = params?.bypddqjepaq.orEmpty(),
            optionTitle = params?.nryhfbdvkyh.orEmpty(),
            pollStartSec = params?.nwnckhtodtr?.tjovrmsrura?.takeIf { it > 0L } ?: 5L,
            pollIntervalSec = params?.nwnckhtodtr?.iyqrzhpvqit?.takeIf { it > 0L } ?: 5L,
            modelCosts = costTable?.qhzxzbadqlg.orEmpty(),
            countCosts = costTable?.bobwgubctkz.orEmpty(),
            durationCosts = costTable?.qettventzpm.orEmpty(),
            ratioCosts = costTable?.zylxdtdvhwh.orEmpty(),
            costSteps = olcchscugnk?.jcrfyhxtecb.orEmpty().mapNotNull { step ->
                step ?: return@mapNotNull null
                TemplateCostStep(
                    op = step.npwftgyrolt,
                    param = step.vgazvgxuqlw,
                    constant = step.roncpnxsefo,
                )
            },
            tutorialType = noazqsohotr,
            tutorialImages = qspolcwofkh?.ifvcrhjssvl.orEmpty().filter { it.isNotBlank() },
            tutorialVideos = qspolcwofkh?.drsuwkcvlyt.orEmpty().filter { it.isNotBlank() },
            tutorialTexts = qspolcwofkh?.zfkglgurzis.orEmpty().filter { it.isNotBlank() },
        )
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        val element = get(key) ?: return null
        if (!element.isJsonPrimitive) return null
        return element.asJsonPrimitive.asString
    }

    private fun JsonObject.longOrNull(key: String): Long? {
        val element = get(key) ?: return null
        if (!element.isJsonPrimitive) return null
        return runCatching { element.asJsonPrimitive.asLong }.getOrNull()
    }

    private const val KEY_TABS = "bfiyxfjkuu"
    private const val KEY_TITLE = "wjzjmqfueg"
    private const val KEY_CATEGORY_TYPE = "pkbxbomlue"
    private const val KEY_ORDER = "nizobbhzxrbvvw"
    private const val KEY_DEFAULT = "copobqqgdwqho"
}