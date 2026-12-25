package com.krealoop.loopsmith.data.model

import androidx.compose.runtime.Immutable

/**
 * Domain model for the interface. The generated server-side model fields are obfuscated names, and the warehouse layer does a mapping here.
 * The UI only touches readable fields; when subsequent interface fields change, only the mapping will be changed.
 */

/** Guest account (/tfookmpfmce). */
data class GuestAccount(
    val guestId: String,
    /** Anonymous login token for visitors, as a backstop for Authorization */
    val anonymousToken: String,
    val anonymous: Boolean,
    /** true means the client needs to poll for refresh */
    val polling: Boolean,
    /** 0=normal, 1/2 is defined by the server */
    val hideMode: Long,
    /** Business status from GetGuestAccount: 0 = keep polling, 1 = OK. */
    val status: Long = 1L,
)

/** Account information (/keydlmgiwvh). */
data class AccountInfo(
    val username: String,
    val email: String,
    val avatarUrl: String,
    val balance: Double,
    val totalRecharge: Double,
    val rechargeLocked: Boolean,
    val playLocked: Boolean,
) {
    companion object {
        val EMPTY = AccountInfo("", "", "", 0.0, 0.0, false, false)
    }
}

/** Basic information (/kwrikobwdgb). */
data class BasicInfo(
    val latestVersion: String,
    val downloadUrl: String,
    val country: String,
    val faqUrl: String,
    val supportEmail: String,
    val privacyUrl: String,
    val userAgreement: String,
    val strongUpdate: Boolean,
    val delisted: Boolean,
    val loginMethods: List<Long>,
    /**
     * `rxeykkoiooz` (can_be_close) from /kwrikobwdgb.
     * The login back button stays visible until a response says the page cannot be closed.
     */
    val canClose: Boolean = true,
    /** `vaubzneqzjq` from /kwrikobwdgb: whether client events may be reported. */
    val reportEvents: Boolean = false,
) {
    companion object {
        val EMPTY = BasicInfo("", "", "", "", "", "", "", false, false, emptyList())
    }
}

/**
 * Home page top tab: Layout JSON (`bfiyxfjkuu`) from `/tdnstehvqsy`.
 * `categoryType` is the category type in the `/plblgjnnliz` request.
 */
@Immutable
data class HomeTab(
    val title: String,
    val categoryType: Long,
    /** Server-provided tab icon; blank means the local icon should be used. */
    val iconUrl: String = "",
)

/** Layout parsing result, [defaultIndex] corresponds to `copobqqgdwqho` on the server side. */
@Immutable
data class HomeLayout(
    val tabs: List<HomeTab>,
    val defaultIndex: Int,
) {
    companion object {
        /** Parsing failed. Category ids are not invented here; they come only from the layout API. */
        val FALLBACK = HomeLayout(tabs = emptyList(), defaultIndex = 0)
    }

    /** True when these tabs were returned by the layout API. The old blank 3/1/4 stand-in is not. */
    fun hasApiTabs(): Boolean {
        if (tabs.isEmpty()) return false
        val invented = tabs.map { it.categoryType } == listOf(3L, 1L, 4L) &&
            tabs.all { it.title.isBlank() }
        return !invented
    }
}

/** The content of a category, including groups (sections). */
@Immutable
data class HomeFeed(
    val title: String,
    val sections: List<HomeSection>,
    /** Category page layout: 0 = vertical sections, 1 = top tabs + one section. */
    val pageStyle: Int = 0,
    /** List nodes returned by the category API, including groups that are not displayed. */
    val sourceListCount: Int = 0,
    /**
     * Sections that can be shown: non-empty, and a supported list style (0..4).
     * `-1` means an older cache that did not store this count.
     */
    val displayableListCount: Int = -1,
) {
    companion object {
        val EMPTY = HomeFeed("", emptyList())
    }
}

/**
 * Home page grouping. `style` determines the card style (0=main column, 1/2/4=horizontal card, 3=large card),
 * `listType` is the "list type" in `/gkncbyjqcjz`, which will be used later in "View More".
 */
@Immutable
data class HomeSection(
    val title: String,
    val subtitle: String,
    val style: Int,
    val listType: Long,
    val coverImageUrl: String,
    val coverVideoUrl: String,
    val items: List<TemplateCard>,
)

/** A card for the homepage/template list. */
@Immutable
data class TemplateCard(
    val id: Long,
    val name: String,
    val description: String,
    val coverImageUrl: String,
    /** It may be a video (mp4/webm/m3u8) or a picture preview */
    val coverVideoUrl: String,
    val credits: Double,
    val durations: List<Long>,
    val ratios: List<String>,
    val models: List<String>,
    val photoHints: List<String> = emptyList(),
    val promptTexts: List<String> = emptyList(),
    val promptParams: List<String> = emptyList(),
    val counts: List<Long> = emptyList(),
    val modelOptions: List<TemplateModel> = emptyList(),
    val randomModel: Boolean = false,
    val buttonText: String = "",
    val pageTitle: String = "",
    val optionTitle: String = "",
    val pollStartSec: Long = 5L,
    val pollIntervalSec: Long = 5L,
    val modelCosts: List<Double> = emptyList(),
    val countCosts: List<Double> = emptyList(),
    val durationCosts: List<Double> = emptyList(),
    val ratioCosts: List<Double> = emptyList(),
    val costSteps: List<TemplateCostStep> = emptyList(),
    /** Tutorial shown before the photo picker; 0 means no tutorial. */
    val tutorialType: Long = 0L,
    val tutorialImages: List<String> = emptyList(),
    val tutorialVideos: List<String> = emptyList(),
    val tutorialTexts: List<String> = emptyList(),
) {
    /** Card display image: Priority is given to the cover image, followed by the cover video (webp/jpg can also be loaded as an image). */
    val imageUrl: String get() = coverImageUrl.ifBlank { coverVideoUrl }

    /** Click to play the address; if it is not a video, it is null and the card cannot be clicked. */
    val playableUrl: String? get() = coverVideoUrl.takeIf { isVideoUrl(it) }

    val hasVideo: Boolean get() = playableUrl != null

    /** How many reference photos the configure page asks for. */
    val requiredPhotos: Int
        get() {
            val hinted = photoHints.count { it.isNotBlank() }
            if (hinted > 0) return hinted
            return if (modelOptions.any { it.needsImage }) 1 else 0
        }

    /** Template cost for the selected model/duration/count/ratio options. */
    fun quotedCost(
        modelIndex: Int = 0,
        durationIndex: Int = 0,
        countIndex: Int = 0,
        ratioIndex: Int = 0,
    ): Double {
        if (costSteps.isEmpty()) return credits.coerceAtLeast(0.0)
        var value = credits
        for (step in costSteps) {
            val operand = if (step.param.isBlank()) {
                step.constant
            } else {
                val key = step.param.trim().lowercase()
                val (list, index) = when {
                    key == "qhzxzbadqlg" || key.contains("model") -> modelCosts to modelIndex
                    key == "bobwgubctkz" || key.contains("count") || key.contains("num") ->
                        countCosts to countIndex
                    key == "qettventzpm" || key.contains("duration") || key.contains("time") ->
                        durationCosts to durationIndex
                    else -> ratioCosts to ratioIndex
                }
                list.getOrElse(index) { 0.0 }
            }
            value = when (step.op.trim()) {
                "-", "－" -> value - operand
                "*", "×" -> value * operand
                "/", "÷" -> if (operand == 0.0) value else value / operand
                else -> value + operand
            }
        }
        return value.coerceAtLeast(0.0)
    }
}

data class TemplateModel(
    val id: Long,
    val name: String,
    val description: String,
    val needsImage: Boolean,
)

data class TemplateCostStep(
    val op: String,
    /** Obfuscated parameter key; blank means [constant]. */
    val param: String,
    val constant: Double,
)

/** Attribution snapshot, the interface and header share the same data. */
data class AttributionInfo(
    val source: String = "",
    val status: String = "",
    val mediaSource: String = "",
    val campaign: String = "",
    val appsFlyerId: String = "",
    val payloadJson: String = "",
    val pending: Boolean = false,
    val error: String? = null,
    /** true indicates that we are currently using the simulated attribution interface. */
    val mock: Boolean = false,
) {
    val hasData: Boolean get() = payloadJson.isNotBlank()
}

/** Video address judgment is used to distinguish "cover video" and "cover preview image". */
fun isVideoUrl(url: String): Boolean {
    val path = url.substringBefore('?').lowercase()
    return path.endsWith(".mp4") || path.endsWith(".webm") || path.endsWith(".m3u8") || path.endsWith(".mov")
}
/** Generated work shown on Profile -> Completed / In Progress. */
data class WorkItem(
    val orderId: String,
    val title: String,
    val cover: String,
    val media: List<String>,
    val video: Boolean,
    val status: Long,
    val createdAt: Long = 0L,
    val templateId: Long = 0L,
    /** 0..1 while the task is running; 1 for completed works. */
    val progress: Float = 0f,
) {
    val running: Boolean get() = status != 2L
}