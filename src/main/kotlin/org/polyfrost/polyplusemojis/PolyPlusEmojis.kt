package org.polyfrost.polyplusemojis

import net.fabricmc.api.ClientModInitializer

class PolyPlusEmojis : ClientModInitializer {
    override fun onInitializeClient() {
        PolyPlusEmojisConfig.preload()
    }
}
