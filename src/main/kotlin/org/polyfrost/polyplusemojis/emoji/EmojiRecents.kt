package org.polyfrost.polyplusemojis.emoji

import net.minecraft.client.Minecraft
import java.io.File
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

object EmojiRecents {
    private const val MAX = 18
    private val SERIALIZER = ListSerializer(String.serializer())

    //? if > 1.8.9 {
    private val file: File by lazy { File(Minecraft.getInstance().gameDirectory, "config/polyplus-emojis/emoji_recents.json") }
    //?} else {
    /*private val file: File by lazy { File(Minecraft.getInstance().gameDir, "config/polyplus-emojis/emoji_recents.json") }
    *///?}
    private val recents = mutableListOf<String>()
    private var loaded = false

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        runCatching {
            if (file.exists()) {
                val stored = Json.decodeFromString(SERIALIZER, file.readText())
                recents.clear()
                stored.filter { EmojiRegistry.resolve(it) != null }.forEach(recents::add)
            }
        }
    }

    private fun persist() {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(Json.encodeToString(SERIALIZER, recents.toList()))
        }
    }

    @JvmStatic
    @Synchronized
    fun entries(): List<EmojiRegistry.EmojiEntry> {
        ensureLoaded()
        val byGlyph = EmojiRegistry.catalog.associateBy { it.glyph }
        return recents.mapNotNull { alias -> EmojiRegistry.resolve(alias)?.let(byGlyph::get) }
    }

    @JvmStatic
    @Synchronized
    fun record(alias: String) {
        if (alias.isEmpty() || EmojiRegistry.resolve(alias) == null) return
        ensureLoaded()
        recents.remove(alias)
        recents.add(0, alias)
        while (recents.size > MAX) recents.removeAt(recents.lastIndex)
        persist()
    }
}
