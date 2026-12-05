plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "26.3-fabric"

stonecutter handlers {
    inherit("json5", "json")
}

stonecutter parameters {
    constants {
        match(current.project.substringAfterLast("-"), "fabric", "ornithe")
    }
    replacements {
        string(eval(current.version, ">= 1.21.11"), "identifier") {
            replace("ResourceLocation", "Identifier")
        }
        regex(eval(current.version, "< 1.21.11") && current.version != "1.8.9") {
            replace(
                "import net.minecraft.resources.Identifier(?!;)",
                "import net.minecraft.resources.ResourceLocation as Identifier",
                "import net.minecraft.resources.ResourceLocation as Identifier",
                "import net.minecraft.resources.Identifier",
            )
        }
        regex(eval(current.version, "= 1.8.9")) {
            replace("net\\.minecraft\\.resources\\.Identifier", "net.minecraft.resource.Identifier", "net\\.minecraft\\.resource\\.Identifier", "net.minecraft.resources.Identifier")
            replace("\\bIdentifier\\.fromNamespaceAndPath\\(", "Identifier(", "\\bIdentifier\\(", "Identifier.fromNamespaceAndPath(")
        }
        string(eval(current.version, "= 1.8.9")) {
            replace("com.mojang.blaze3d.platform.InputConstants", "org.polyfrost.oneconfig.internal.legacy.InputConstants")
            replace("net.minecraft.network.chat.contents.TranslatableContents", "org.polyfrost.oneconfig.internal.legacy.chat.TranslatableContents")
            replace("net.minecraft.network.chat.contents.PlainTextContents", "org.polyfrost.oneconfig.internal.legacy.chat.PlainTextContents")
            replace("net.minecraft.network.chat.", "org.polyfrost.oneconfig.internal.legacy.chat.")
            replace("net.minecraft.util.FormattedCharSequence", "org.polyfrost.oneconfig.internal.legacy.chat.FormattedCharSequence")
            replace("net.minecraft.client.gui.screens.Screen", "net.minecraft.client.gui.screen.Screen")
        }
    }
}

stonecutter tasks {
    order("runClient")
}
