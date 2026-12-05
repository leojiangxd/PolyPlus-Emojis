package org.polyfrost.polyplusemojis

import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch

object PolyPlusEmojisConfig : Config("polyplus-emojis.json", "PolyPlus Emojis", Category.OTHER) {
    @JvmStatic
    @Switch(
        title = "Chat Emoji",
        description = "Render :shortcode: and unicode emoji (e.g. :sob:) as Twemoji images in chat, and suggest them as you type.",
    )
    var showChatEmoji = true
}
