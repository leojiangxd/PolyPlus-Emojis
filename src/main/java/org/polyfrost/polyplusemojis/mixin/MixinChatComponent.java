package org.polyfrost.polyplusemojis.mixin;

//? if > 1.8.9 {
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;

//? if < 1.21.11 {
/*import net.minecraft.network.chat.FormattedText;
import org.polyfrost.polyplusemojis.emoji.EmojiRegistry;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
*///?}

// from 1.21.11 on, MixinGuiMessage does this job and this mixin is not registered
@Mixin(ChatComponent.class)
public class MixinChatComponent {
    //? if < 1.21.11 {
    /*// emoji are applied to the display lines only, so the stored message stays comparable for chat compacting mods
    @ModifyArg(
        method = "addMessageToDisplayQueue",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/client/gui/Font;)Ljava/util/List;"),
        index = 0
    )
    private FormattedText emojiLines(FormattedText text) {
        return EmojiRegistry.transformForViewer(text);
    }
    *///?}
}
//?} else {
/*import net.minecraft.client.gui.chat.ChatGui;
import net.minecraft.text.Text;
import org.polyfrost.polyplusemojis.emoji.EmojiRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ChatGui.class)
public class MixinChatComponent {
    // emoji are applied to the display lines only, so the stored message stays comparable for chat compacting mods
    @ModifyArg(
        method = "addMessage(Lnet/minecraft/text/Text;IIZ)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/TextRenderUtils;wrapText(Lnet/minecraft/text/Text;ILnet/minecraft/client/render/TextRenderer;ZZ)Ljava/util/List;"),
        index = 0
    )
    private Text emojiLines(Text text) {
        return EmojiRegistry.transformLegacy(text);
    }
}
*///?}
