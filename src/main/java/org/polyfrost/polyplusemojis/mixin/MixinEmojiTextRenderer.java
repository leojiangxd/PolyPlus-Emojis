package org.polyfrost.polyplusemojis.mixin;

//? if = 1.8.9 {
/*import net.minecraft.client.render.TextRenderer;
import org.polyfrost.polyplusemojis.emoji.EmojiFont;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TextRenderer.class)
public abstract class MixinEmojiTextRenderer {
    @Shadow private float x;
    @Shadow private float y;
    @Shadow private float a;

    @Unique private boolean polyplusemojis$shadowLayer;

    @Inject(method = "drawLayer(Ljava/lang/String;Z)V", at = @At("HEAD"))
    private void polyplusemojis$trackShadow(String text, boolean shadow, CallbackInfo ci) {
        polyplusemojis$shadowLayer = shadow;
    }

    @Inject(method = "drawGlyph", at = @At("HEAD"), cancellable = true)
    private void polyplusemojis$drawEmoji(char chr, boolean italic, CallbackInfoReturnable<Float> cir) {
        int index = EmojiFont.legacyIndex(chr);
        if (index < 0) return;
        if (!polyplusemojis$shadowLayer) EmojiFont.drawLegacy(index, x, y, a);
        cir.setReturnValue(EmojiFont.LEGACY_ADVANCE);
    }

    @Inject(method = "getWidth(C)I", at = @At("HEAD"), cancellable = true)
    private void polyplusemojis$emojiWidth(char chr, CallbackInfoReturnable<Integer> cir) {
        if (EmojiFont.legacyIndex(chr) >= 0) cir.setReturnValue((int) EmojiFont.LEGACY_ADVANCE);
    }
}
*///?}
