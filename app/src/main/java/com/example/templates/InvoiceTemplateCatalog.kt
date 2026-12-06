package com.example.templates

import androidx.compose.ui.graphics.Color

enum class InvoiceTemplateType(
    val id: String,
    val title: String,
    val subtitle: String,
    val defaultAccentHex: String,
    val recommendedFor: String
) {
    CLASSIC_PROFESSIONAL(
        id = "classic_professional",
        title = "Classic Professional",
        subtitle = "Double-framed traditional Indian tax invoice grid",
        defaultAccentHex = "#1E3A8A",
        recommendedFor = "Standard Retail"
    ),
    MODERN_MINIMAL(
        id = "modern_minimal",
        title = "Modern Minimal",
        subtitle = "Clean Swiss whitespace layout with hairline rules",
        defaultAccentHex = "#0F172A",
        recommendedFor = "Non-GST Cash Bill"
    ),
    PREMIUM_BLACK(
        id = "premium_black",
        title = "Premium Black",
        subtitle = "Obsidian flagship banner with gold-accented totals",
        defaultAccentHex = "#111827",
        recommendedFor = "Flagship Smartphones"
    ),
    ELEGANT_BLUE(
        id = "elegant_blue",
        title = "Elegant Blue",
        subtitle = "Sapphire header ribbon with dual info cards",
        defaultAccentHex = "#1565C0",
        recommendedFor = "Corporate & B2B"
    ),
    COLORFUL_RETAIL(
        id = "colorful_retail",
        title = "Colorful Retail",
        subtitle = "Vibrant multi-badge mobile showroom invoice",
        defaultAccentHex = "#7C3AED",
        recommendedFor = "Accessories & Retail"
    ),
    COMPACT_THERMAL(
        id = "compact_thermal",
        title = "Compact Thermal Receipt",
        subtitle = "80mm monospace POS roll with dashed dividers",
        defaultAccentHex = "#0F172A",
        recommendedFor = "80mm Thermal Roll"
    ),
    GST_PROFESSIONAL(
        id = "gst_professional",
        title = "GST Professional",
        subtitle = "HSN-wise CGST/SGST tax matrix & amount in words",
        defaultAccentHex = "#0D9488",
        recommendedFor = "GST Tax Invoice"
    ),
    PREMIUM_ELECTRONICS(
        id = "premium_electronics",
        title = "Premium Electronics",
        subtitle = "IMEI, serial & warranty certificate layout",
        defaultAccentHex = "#0284C7",
        recommendedFor = "IMEI & Warranty"
    );

    companion object {
        fun fromId(id: String): InvoiceTemplateType {
            return entries.firstOrNull { it.id == id } ?: CLASSIC_PROFESSIONAL
        }
    }
}

enum class PaperFormat(
    val key: String,
    val label: String,
    val shortLabel: String,
    val widthPt: Int,
    val heightPt: Int,
    val isThermalRoll: Boolean
) {
    A4("A4", "A4 (210×297mm)", "A4", 595, 842, false),
    A5("A5", "A5 (148×210mm)", "A5", 420, 595, false),
    LETTER("LETTER", "Letter (8.5×11\")", "Letter", 612, 792, false),
    THERMAL_80MM("80MM", "80mm Thermal (3\")", "80mm Roll", 226, 680, true),
    THERMAL_58MM("58MM", "58mm Thermal (2\")", "58mm Roll", 164, 620, true),
    MINI_4X6("4X6", "4×6\" Mini Receipt", "4×6\" Mini", 288, 432, false);

    companion object {
        fun fromKey(key: String): PaperFormat = entries.firstOrNull { it.key == key } ?: A4
    }
}

enum class LogoPlacement(val key: String, val label: String) {
    LEFT("LEFT", "Left"),
    CENTER("CENTER", "Center"),
    RIGHT("RIGHT", "Right"),
    NONE("NONE", "Hidden");

    companion object {
        fun fromKey(key: String): LogoPlacement = entries.firstOrNull { it.key == key } ?: LEFT
    }
}

enum class TemplateFontKey(val key: String, val label: String) {
    SANS("SANS", "Plus Jakarta Sans"),
    OUTFIT("OUTFIT", "Outfit Modern"),
    SERIF("SERIF", "Playfair Classic"),
    MONO("MONO", "JetBrains Mono");

    companion object {
        fun fromKey(key: String): TemplateFontKey = entries.firstOrNull { it.key == key } ?: SANS
    }
}

data class TemplateConfig(
    val paperFormat: String = "A4",
    val logoPlacement: String = "LEFT",
    val accentColorHex: String = "#1565C0",
    val fontKey: String = "SANS",
    val showGstin: Boolean = true,
    val showPhone: Boolean = true,
    val showAddress: Boolean = true,
    val showImei: Boolean = true,
    val showHsn: Boolean = true,
    val showWarranty: Boolean = true,
    val showDiscount: Boolean = true,
    val showPaymentDetails: Boolean = true,
    val showQrCode: Boolean = true,
    val showSignature: Boolean = true,
    val showStamp: Boolean = true,
    val showTerms: Boolean = true,
    val showFooter: Boolean = true
) {
    fun accentColor(): Color {
        return runCatching { Color(android.graphics.Color.parseColor(accentColorHex)) }
            .getOrDefault(Color(0xFF1565C0))
    }

    fun accentInt(): Int {
        return runCatching { android.graphics.Color.parseColor(accentColorHex) }
            .getOrDefault(0xFF1565C0.toInt())
    }

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "paperFormat" to paperFormat,
        "logoPlacement" to logoPlacement,
        "accentColorHex" to accentColorHex,
        "fontKey" to fontKey,
        "showGstin" to showGstin,
        "showPhone" to showPhone,
        "showAddress" to showAddress,
        "showImei" to showImei,
        "showHsn" to showHsn,
        "showWarranty" to showWarranty,
        "showDiscount" to showDiscount,
        "showPaymentDetails" to showPaymentDetails,
        "showQrCode" to showQrCode,
        "showSignature" to showSignature,
        "showStamp" to showStamp,
        "showTerms" to showTerms,
        "showFooter" to showFooter
    )

    companion object {
        fun fromFirestoreMap(map: Map<String, Any?>?): TemplateConfig {
            if (map == null) return TemplateConfig()
            return TemplateConfig(
                paperFormat = (map["paperFormat"] as? String) ?: "A4",
                logoPlacement = (map["logoPlacement"] as? String) ?: "LEFT",
                accentColorHex = (map["accentColorHex"] as? String) ?: "#1565C0",
                fontKey = (map["fontKey"] as? String) ?: "SANS",
                showGstin = (map["showGstin"] as? Boolean) ?: true,
                showPhone = (map["showPhone"] as? Boolean) ?: true,
                showAddress = (map["showAddress"] as? Boolean) ?: true,
                showImei = (map["showImei"] as? Boolean) ?: true,
                showHsn = (map["showHsn"] as? Boolean) ?: true,
                showWarranty = (map["showWarranty"] as? Boolean) ?: true,
                showDiscount = (map["showDiscount"] as? Boolean) ?: true,
                showPaymentDetails = (map["showPaymentDetails"] as? Boolean) ?: true,
                showQrCode = (map["showQrCode"] as? Boolean) ?: true,
                showSignature = (map["showSignature"] as? Boolean) ?: true,
                showStamp = (map["showStamp"] as? Boolean) ?: true,
                showTerms = (map["showTerms"] as? Boolean) ?: true,
                showFooter = (map["showFooter"] as? Boolean) ?: true
            )
        }
    }
}

val TemplateAccentPalette = listOf(
    "#1565C0",
    "#1E3A8A",
    "#0D9488",
    "#7C3AED",
    "#111827",
    "#DC2626",
    "#EA580C",
    "#059669"
)
