package com.sunmi.tapro.taplink.saf.model

/** Message type used by [MessageCard] to determine styling. */
enum class MessageType { ERROR, WARNING, INFO, SUCCESS }

/** Actions a user can take from a [MessageCard]. */
enum class MessageAction { RETRY, SETTINGS, DISMISS, DETAILS, CONTACT_SUPPORT, CANCEL }

/**
 * User-facing notification model shown by [MessageCard].
 */
data class Message(
    val type: MessageType,
    val title: String,
    val content: String,
    val actions: List<MessageAction> = emptyList()
)
