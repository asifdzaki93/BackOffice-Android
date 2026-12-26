package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.microsoft.fluent.mobile.icons.R

/**
 * Koleksi terpusat Microsoft Fluent UI System Icons resmi (com.microsoft.design:fluent-system-icons).
 * Semua ikon menggunakan pasangan Regular (non-aktif/outline) dan Filled (aktif/solid) khas Fluent 2.
 */
object FluentIcons {
    // Navigasi Utama
    val HomeRegular = R.drawable.ic_fluent_home_24_regular
    val HomeFilled = R.drawable.ic_fluent_home_24_filled
    val BoxRegular = R.drawable.ic_fluent_box_24_regular
    val BoxFilled = R.drawable.ic_fluent_box_24_filled
    val ReceiptRegular = R.drawable.ic_fluent_receipt_24_regular
    val ReceiptFilled = R.drawable.ic_fluent_receipt_24_filled
    val CartRegular = R.drawable.ic_fluent_cart_24_regular
    val CartFilled = R.drawable.ic_fluent_cart_24_filled
    val GridRegular = R.drawable.ic_fluent_grid_24_regular
    val GridFilled = R.drawable.ic_fluent_grid_24_filled

    // Navigasi & Aksi Top Bar
    val ChevronLeft = R.drawable.ic_fluent_chevron_left_24_regular
    val ChevronDown = R.drawable.ic_fluent_chevron_down_16_regular
    val ChevronRight = R.drawable.ic_fluent_chevron_right_16_regular
    val ArrowSync = R.drawable.ic_fluent_arrow_sync_24_regular
    val Add = R.drawable.ic_fluent_add_24_filled
    val Search = R.drawable.ic_fluent_search_20_regular
    val Dismiss = R.drawable.ic_fluent_dismiss_20_regular
    val Checkmark = R.drawable.ic_fluent_checkmark_16_filled
    val CheckmarkCircleFilled = R.drawable.ic_fluent_checkmark_circle_20_filled
    val WarningFilled = R.drawable.ic_fluent_warning_20_filled

    // KPI & Modul Bisnis
    val Money = R.drawable.ic_fluent_money_24_regular
    val ArrowSwap = R.drawable.ic_fluent_arrow_swap_24_regular
    val Wallet = R.drawable.ic_fluent_wallet_24_regular
    val DataTrending = R.drawable.ic_fluent_data_trending_24_regular
    val DocumentPdf = R.drawable.ic_fluent_document_pdf_24_regular
    val ShieldKeyhole = R.drawable.ic_fluent_shield_keyhole_24_regular
    val Settings = R.drawable.ic_fluent_settings_24_regular

    // Autentikasi & Pengaturan
    val Server = R.drawable.ic_fluent_server_20_regular
    val Person = R.drawable.ic_fluent_person_20_regular
    val LockClosed = R.drawable.ic_fluent_lock_closed_20_regular
    val Eye = R.drawable.ic_fluent_eye_20_regular
    val EyeOff = R.drawable.ic_fluent_eye_off_20_regular
    val SignOut = R.drawable.ic_fluent_sign_out_20_regular
    val Moon = R.drawable.ic_fluent_weather_moon_20_regular
    val Sunny = R.drawable.ic_fluent_weather_sunny_20_regular
    val Layer = R.drawable.ic_fluent_layer_20_regular
    val LocalLanguage = R.drawable.ic_fluent_local_language_20_regular
    val Accessibility = R.drawable.ic_fluent_accessibility_20_regular

    // Aksi Operasional & Master
    val Print = R.drawable.ic_fluent_print_20_regular
    val BarcodeScanner = R.drawable.ic_fluent_barcode_scanner_20_regular
    val Tag = R.drawable.ic_fluent_tag_20_regular
    val Edit = R.drawable.ic_fluent_edit_20_regular
    val Download = R.drawable.ic_fluent_arrow_download_20_regular
    val Save = R.drawable.ic_fluent_save_20_regular
    val People = R.drawable.ic_fluent_people_20_regular
    val BuildingShop = R.drawable.ic_fluent_building_shop_20_regular
    val PersonBadge = R.drawable.ic_fluent_contact_card_20_regular

    // Filter, Form & Dialog BackOffice
    val Filter = R.drawable.ic_fluent_filter_20_regular
    val FilterDismiss = R.drawable.ic_fluent_filter_dismiss_20_regular
    val Calendar = R.drawable.ic_fluent_calendar_20_regular
    val ErrorCircleFilled = R.drawable.ic_fluent_error_circle_20_filled
    val InfoFilled = R.drawable.ic_fluent_info_20_filled
    val Image = R.drawable.ic_fluent_image_24_regular
    val SubtractSmall = R.drawable.ic_fluent_subtract_16_filled
    val AddSmall = R.drawable.ic_fluent_add_16_filled
    val Calculator = R.drawable.ic_fluent_calculator_20_regular
    val Delete = R.drawable.ic_fluent_delete_20_regular
    val Location = R.drawable.ic_fluent_location_20_regular
    val Mail = R.drawable.ic_fluent_mail_20_regular
    val Call = R.drawable.ic_fluent_call_20_regular
    val ArrowReset = R.drawable.ic_fluent_arrow_reset_20_regular
    val DocumentTable = R.drawable.ic_fluent_table_20_regular
    val Share = R.drawable.ic_fluent_share_20_regular

    // AI, Menu, Chat & Kamera (pengganti Material Icons)
    val Sparkle = R.drawable.ic_fluent_sparkle_20_regular
    val SparkleFilled = R.drawable.ic_fluent_sparkle_24_filled
    val BotSparkleFilled = R.drawable.ic_fluent_bot_sparkle_24_filled
    val MoreVertical = R.drawable.ic_fluent_more_vertical_24_regular
    val ArrowLeft = R.drawable.ic_fluent_arrow_left_24_regular
    val ChatAdd = R.drawable.ic_fluent_chat_add_20_regular
    val SendFilled = R.drawable.ic_fluent_send_20_filled
    val Copy = R.drawable.ic_fluent_copy_20_regular
    val TextBulletList = R.drawable.ic_fluent_text_bullet_list_20_regular
    val Camera = R.drawable.ic_fluent_camera_24_regular
    val CameraSwitch = R.drawable.ic_fluent_camera_switch_24_regular
    val Flash = R.drawable.ic_fluent_flash_24_filled
    val FlashOff = R.drawable.ic_fluent_flash_off_24_regular
}

@Composable
fun FluentIcon(
    @DrawableRes resId: Int,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    Icon(
        painter = painterResource(id = resId),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint
    )
}
