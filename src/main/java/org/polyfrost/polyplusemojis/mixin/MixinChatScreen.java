package org.polyfrost.polyplusemojis.mixin;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.polyfrost.polyplusemojis.emoji.EmojiChatPicker;
import org.polyfrost.polyplusemojis.emoji.EmojiRegistry;
import org.polyfrost.polyplusemojis.emoji.EmojiOverlayAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?}

//? if >= 1.21.10 {
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//?}

//? if < 26.1 {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}

@Mixin(ChatScreen.class)
public abstract class MixinChatScreen extends Screen implements EmojiOverlayAccess {
    @Shadow protected EditBox input;
    @Shadow private CommandSuggestions commandSuggestions;

    protected MixinChatScreen(Component title) {
        super(title);
    }

    @Unique private static final Pattern EMOJIS_TOKEN = Pattern.compile("(?<![A-Za-z0-9_:/.+\\-]):([a-z0-9_+\\-]{2,})$");
    @Unique private static final int EMOJIS_MAX = 10;
    @Unique private static final int EMOJIS_LINE_H = 12;
    @Unique private static final int EMOJIS_CHAT_BACKGROUND = 0x80000000;

    @Unique private final EmojiChatPicker polyplusemojis$picker = new EmojiChatPicker();

    @Unique private List<String> polyplusemojis$suggestions = Collections.emptyList();
    @Unique private int polyplusemojis$selected = 0;
    @Unique private int polyplusemojis$tokenStart = -1;
    @Unique private String polyplusemojis$token = null;
    @Unique private int polyplusemojis$dismissedStart = -1;

    @Override
    public boolean polyplusemojis$emojiOverlayOpen() {
        return polyplusemojis$picker.isOpen() || !polyplusemojis$suggestions.isEmpty();
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void polyplusemojis$installEmojiFormatter(CallbackInfo ci) {
        if (input == null) return;
        //? if >= 1.21.10 {
        input.addFormatter((str, offset) -> polyplusemojis$formatInput(str));
        //?} else {
        /*input.setFormatter((str, offset) -> polyplusemojis$formatInput(str));
        *///?}
    }

    @Unique
    private FormattedCharSequence polyplusemojis$formatInput(String str) {
        if (EmojiRegistry.enabled()) {
            FormattedCharSequence styled = EmojiRegistry.styleInput(str, Style.EMPTY);
            if (styled != null) return styled;
        }
        return FormattedCharSequence.forward(str, Style.EMPTY);
    }

    @Unique
    private void polyplusemojis$refresh() {
        polyplusemojis$suggestions = Collections.emptyList();
        polyplusemojis$tokenStart = -1;
        if (input == null || !EmojiRegistry.enabled()) {
            polyplusemojis$token = null;
            return;
        }
        if (commandSuggestions != null && commandSuggestions.isVisible()) {
            polyplusemojis$token = null;
            return;
        }
        String value = input.getValue();
        int cursor = Math.min(input.getCursorPosition(), value.length());
        Matcher m = EMOJIS_TOKEN.matcher(value.substring(0, cursor));
        if (!m.find()) {
            polyplusemojis$dismissedStart = -1;
            polyplusemojis$token = null;
            return;
        }
        if (m.start() == polyplusemojis$dismissedStart) {
            polyplusemojis$token = null;
            return;
        }
        polyplusemojis$dismissedStart = -1;
        String prefix = m.group(1);
        List<String> found = EmojiRegistry.completions(prefix, EMOJIS_MAX);
        if (found.isEmpty()) {
            polyplusemojis$token = null;
            return;
        }
        if (!prefix.equals(polyplusemojis$token)) {
            polyplusemojis$selected = 0;
            polyplusemojis$token = prefix;
        }
        polyplusemojis$suggestions = found;
        polyplusemojis$tokenStart = m.start();
        if (polyplusemojis$selected >= found.size()) polyplusemojis$selected = 0;
    }

    @Unique
    private boolean polyplusemojis$accept() {
        if (polyplusemojis$suggestions.isEmpty() || polyplusemojis$tokenStart < 0) return false;
        String alias = polyplusemojis$suggestions.get(polyplusemojis$selected);
        String value = input.getValue();
        int cursor = Math.min(input.getCursorPosition(), value.length());
        String before = value.substring(0, polyplusemojis$tokenStart);
        String after = value.substring(cursor);
        String insert = ":" + alias + ":";
        input.setValue(before + insert + after);
        input.setCursorPosition((before + insert).length());
        polyplusemojis$suggestions = Collections.emptyList();
        polyplusemojis$tokenStart = -1;
        polyplusemojis$token = null;
        return true;
    }

    @Unique
    private boolean polyplusemojis$handleKey(int key, boolean shiftDown) {
        if (polyplusemojis$picker.handleKey(key, shiftDown, this::polyplusemojis$insertEmoji)) return true;
        if (polyplusemojis$suggestions.isEmpty()) return false;
        int n = polyplusemojis$suggestions.size();
        switch (key) {
            case InputConstants.KEY_UP:
                polyplusemojis$selected = (polyplusemojis$selected - 1 + n) % n;
                return true;
            case InputConstants.KEY_DOWN:
                polyplusemojis$selected = (polyplusemojis$selected + 1) % n;
                return true;
            case InputConstants.KEY_TAB:
            case InputConstants.KEY_RETURN:
            case InputConstants.KEY_NUMPADENTER:
                return polyplusemojis$accept();
            case InputConstants.KEY_ESCAPE:
                polyplusemojis$dismissedStart = polyplusemojis$tokenStart;
                polyplusemojis$suggestions = Collections.emptyList();
                polyplusemojis$tokenStart = -1;
                polyplusemojis$token = null;
                return true;
            default:
                return false;
        }
    }

    @Inject(
        //? if >= 26.4 {
        method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
        //?} elif >= 26.1 {
        /*method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
        *///?} else {
        /*method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
        *///?}
        at = @At("TAIL")
    )
    private void polyplusemojis$renderEmoji(
        //? if >= 26.1 {
        GuiGraphicsExtractor graphics,
        //?} else {
        /*GuiGraphics graphics,
        *///?}
        //? if < 26.4
        //int mouseX, int mouseY, float delta,
        CallbackInfo ci
    ) {
        // Vanilla draws chat lines in this same stratum, and text renders after all fills in a stratum,
        // so without this the chat text shows on top of the picker panel and suggestion list.
        //? if >= 1.21.6
        graphics.nextStratum();
        Font font = Minecraft.getInstance().font;
        if (input != null && EmojiRegistry.enabled()) {
            polyplusemojis$picker.layout(input.getX(), input.getY(), input.getWidth());
            //? if >= 26.4 {
            polyplusemojis$picker.render(graphics, font, graphics.mouseX(), graphics.mouseY());
            //?} else
            //polyplusemojis$picker.render(graphics, font, mouseX, mouseY);
        }
        polyplusemojis$refresh();
        if (polyplusemojis$suggestions.isEmpty() || polyplusemojis$picker.isOpen()) return;
        int x = input.getX();
        int bottom = input.getY() - 2;
        int top = bottom - polyplusemojis$suggestions.size() * EMOJIS_LINE_H;
        int width = 0;
        for (String a : polyplusemojis$suggestions) width = Math.max(width, font.width(EmojiRegistry.suggestionRow(a)));
        width += 6;
        graphics.fill(x, top, x + width, bottom, Minecraft.getInstance().options.getBackgroundColor(EMOJIS_CHAT_BACKGROUND));
        for (int i = 0; i < polyplusemojis$suggestions.size(); i++) {
            int rowY = top + i * EMOJIS_LINE_H;
            if (i == polyplusemojis$selected) graphics.fill(x, rowY, x + width, rowY + EMOJIS_LINE_H, 0x40FFFFFF);
            int color = i == polyplusemojis$selected ? 0xFFFFFF00 : 0xFFAAAAAA;
            //? if >= 26.1 {
            graphics.text(font, EmojiRegistry.suggestionRow(polyplusemojis$suggestions.get(i)), x + 3, rowY + 2, color);
            //?} else {
            /*graphics.drawString(font, EmojiRegistry.suggestionRow(polyplusemojis$suggestions.get(i)), x + 3, rowY + 2, color);
            *///?}
        }
    }

    //? if >= 1.21.10 {
    @Override
    public boolean charTyped(CharacterEvent event) {
        return polyplusemojis$picker.charTyped(event.codepoint()) || super.charTyped(event);
    }
    //?} else {
    /*@Override
    public boolean charTyped(char codepoint, int modifiers) {
        return polyplusemojis$picker.charTyped(codepoint) || super.charTyped(codepoint, modifiers);
    }
    *///?}

    @WrapMethod(
        //? if >= 1.21.10 {
        method = "keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z"
        //?} else {
        /*method = "keyPressed(III)Z"
        *///?}
    )
    //? if >= 1.21.10 {
    private boolean polyplusemojis$keyPressed(KeyEvent event, Operation<Boolean> original) {
        return polyplusemojis$handleKey(event.key(), event.hasShiftDown()) || original.call(event);
    }
    //?} else {
    /*private boolean polyplusemojis$keyPressed(int key, int scan, int mods, Operation<Boolean> original) {
        return polyplusemojis$handleKey(key, Screen.hasShiftDown()) || original.call(key, scan, mods);
    }
    *///?}

    @Unique
    private boolean polyplusemojis$emojiClicked(double mouseX, double mouseY, int button, boolean shiftDown) {
        if (input == null || !EmojiRegistry.enabled()) return false;
        polyplusemojis$picker.layout(input.getX(), input.getY(), input.getWidth());
        return polyplusemojis$picker.mouseClicked(mouseX, mouseY, button, shiftDown, this::polyplusemojis$insertEmoji);
    }

    @Unique
    private boolean polyplusemojis$emojiScrolled(double mouseX, double mouseY, double deltaY) {
        if (input == null || !EmojiRegistry.enabled()) return false;
        polyplusemojis$picker.layout(input.getX(), input.getY(), input.getWidth());
        return polyplusemojis$picker.mouseScrolled(mouseX, mouseY, deltaY);
    }

    @Unique
    private void polyplusemojis$insertEmoji(String alias) {
        String value = input.getValue();
        int cursor = Math.min(input.getCursorPosition(), value.length());
        String insert = ":" + alias + ":";
        input.setValue(value.substring(0, cursor) + insert + value.substring(cursor));
        input.setCursorPosition(cursor + insert.length());
    }

    @WrapMethod(
        //? if >= 1.21.10 {
        method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"
        //?} else {
        /*method = "mouseClicked(DDI)Z"
        *///?}
    )
    //? if >= 1.21.10 {
    private boolean polyplusemojis$mouseClicked(MouseButtonEvent event, boolean doubleClick, Operation<Boolean> original) {
        if (polyplusemojis$emojiClicked(event.x(), event.y(), event.button(), event.hasShiftDown())) return true;
        return original.call(event, doubleClick);
    }
    //?} else {
    /*private boolean polyplusemojis$mouseClicked(double mouseX, double mouseY, int button, Operation<Boolean> original) {
        if (polyplusemojis$emojiClicked(mouseX, mouseY, button, Screen.hasShiftDown())) return true;
        return original.call(mouseX, mouseY, button);
    }
    *///?}

    @WrapMethod(method = "mouseScrolled(DDDD)Z")
    private boolean polyplusemojis$mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY, Operation<Boolean> original) {
        if (polyplusemojis$emojiScrolled(mouseX, mouseY, deltaY)) return true;
        return original.call(mouseX, mouseY, deltaX, deltaY);
    }
}
//?} else {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiElement;
import net.minecraft.client.gui.screen.game.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.render.TextRenderer;
import org.lwjgl.input.Mouse;
import com.mojang.blaze3d.platform.InputConstants;
import org.polyfrost.oneconfig.internal.legacy.KeyCodes;
import org.polyfrost.polyplusemojis.emoji.EmojiChatPicker;
import org.polyfrost.polyplusemojis.emoji.EmojiRegistry;
import org.polyfrost.polyplusemojis.emoji.EmojiOverlayAccess;
import org.polyfrost.polyplusemojis.emoji.PickerGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Mixin(ChatScreen.class)
public abstract class MixinChatScreen extends Screen implements EmojiOverlayAccess {
    @Shadow protected TextFieldWidget chatField;

    @Unique private static final Pattern EMOJIS_TOKEN = Pattern.compile("(?<![A-Za-z0-9_:/.+\\-]):([a-z0-9_+\\-]{2,})$");
    @Unique private static final int EMOJIS_MAX = 10;
    @Unique private static final int EMOJIS_LINE_H = 12;
    @Unique private static final int EMOJIS_CHAT_BACKGROUND = 0x80000000;

    @Unique private final EmojiChatPicker polyplusemojis$picker = new EmojiChatPicker();

    @Unique private List<String> polyplusemojis$suggestions = Collections.emptyList();
    @Unique private int polyplusemojis$selected = 0;
    @Unique private int polyplusemojis$tokenStart = -1;
    @Unique private String polyplusemojis$token = null;
    @Unique private int polyplusemojis$dismissedStart = -1;

    @Override
    public boolean polyplusemojis$emojiOverlayOpen() {
        return polyplusemojis$picker.isOpen() || !polyplusemojis$suggestions.isEmpty();
    }

    @Unique
    private void polyplusemojis$layout() {
        polyplusemojis$picker.layout(chatField.x, chatField.y, chatField.getInnerWidth());
    }

    @Unique
    private void polyplusemojis$refresh() {
        polyplusemojis$suggestions = Collections.emptyList();
        polyplusemojis$tokenStart = -1;
        if (chatField == null || !EmojiRegistry.enabled()) {
            polyplusemojis$token = null;
            return;
        }
        String value = chatField.getText();
        int cursor = Math.min(chatField.getCursor(), value.length());
        Matcher m = EMOJIS_TOKEN.matcher(value.substring(0, cursor));
        if (!m.find()) {
            polyplusemojis$dismissedStart = -1;
            polyplusemojis$token = null;
            return;
        }
        if (m.start() == polyplusemojis$dismissedStart) {
            polyplusemojis$token = null;
            return;
        }
        polyplusemojis$dismissedStart = -1;
        String prefix = m.group(1);
        List<String> found = EmojiRegistry.completions(prefix, EMOJIS_MAX);
        if (found.isEmpty()) {
            polyplusemojis$token = null;
            return;
        }
        if (!prefix.equals(polyplusemojis$token)) {
            polyplusemojis$selected = 0;
            polyplusemojis$token = prefix;
        }
        polyplusemojis$suggestions = found;
        polyplusemojis$tokenStart = m.start();
        if (polyplusemojis$selected >= found.size()) polyplusemojis$selected = 0;
    }

    @Unique
    private boolean polyplusemojis$accept() {
        if (polyplusemojis$suggestions.isEmpty() || polyplusemojis$tokenStart < 0) return false;
        String alias = polyplusemojis$suggestions.get(polyplusemojis$selected);
        String value = chatField.getText();
        int cursor = Math.min(chatField.getCursor(), value.length());
        String before = value.substring(0, polyplusemojis$tokenStart);
        String after = value.substring(cursor);
        String insert = ":" + alias + ":";
        chatField.setText(before + insert + after);
        chatField.setCursor((before + insert).length());
        polyplusemojis$suggestions = Collections.emptyList();
        polyplusemojis$tokenStart = -1;
        polyplusemojis$token = null;
        return true;
    }

    @Unique
    private boolean polyplusemojis$handleKey(int key, boolean shiftDown) {
        if (polyplusemojis$picker.handleKey(key, shiftDown, this::polyplusemojis$insertEmoji)) return true;
        if (polyplusemojis$suggestions.isEmpty()) return false;
        int n = polyplusemojis$suggestions.size();
        switch (key) {
            case InputConstants.KEY_UP:
                polyplusemojis$selected = (polyplusemojis$selected - 1 + n) % n;
                return true;
            case InputConstants.KEY_DOWN:
                polyplusemojis$selected = (polyplusemojis$selected + 1) % n;
                return true;
            case InputConstants.KEY_TAB:
            case InputConstants.KEY_RETURN:
            case InputConstants.KEY_NUMPADENTER:
                return polyplusemojis$accept();
            case InputConstants.KEY_ESCAPE:
                polyplusemojis$dismissedStart = polyplusemojis$tokenStart;
                polyplusemojis$suggestions = Collections.emptyList();
                polyplusemojis$tokenStart = -1;
                polyplusemojis$token = null;
                return true;
            default:
                return false;
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void polyplusemojis$renderEmoji(int mouseX, int mouseY, float delta, CallbackInfo ci) {
        TextRenderer font = Minecraft.getInstance().textRenderer;
        if (chatField != null && EmojiRegistry.enabled()) {
            polyplusemojis$layout();
            polyplusemojis$picker.render(PickerGraphics.INSTANCE, font, mouseX, mouseY);
        }
        polyplusemojis$refresh();
        if (polyplusemojis$suggestions.isEmpty() || polyplusemojis$picker.isOpen()) return;
        int x = chatField.x;
        int bottom = chatField.y - 2;
        int top = bottom - polyplusemojis$suggestions.size() * EMOJIS_LINE_H;
        int width = 0;
        for (String a : polyplusemojis$suggestions) width = Math.max(width, font.getWidth(EmojiRegistry.suggestionText(a)));
        width += 6;
        GuiElement.fill(x, top, x + width, bottom, EMOJIS_CHAT_BACKGROUND);
        for (int i = 0; i < polyplusemojis$suggestions.size(); i++) {
            int rowY = top + i * EMOJIS_LINE_H;
            if (i == polyplusemojis$selected) GuiElement.fill(x, rowY, x + width, rowY + EMOJIS_LINE_H, 0x40FFFFFF);
            int color = i == polyplusemojis$selected ? 0xFFFFFF00 : 0xFFAAAAAA;
            font.drawWithShadow(EmojiRegistry.suggestionText(polyplusemojis$suggestions.get(i)), x + 3, rowY + 2, color);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void polyplusemojis$keyPressed(char chr, int key, CallbackInfo ci) {
        if (polyplusemojis$handleKey(KeyCodes.fromLegacy(key).getValue(), Screen.isShiftDown())
                || (chr >= ' ' && polyplusemojis$picker.charTyped(chr))) {
            ci.cancel();
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void polyplusemojis$mouseClicked(int mouseX, int mouseY, int button, CallbackInfo ci) {
        if (chatField == null || !EmojiRegistry.enabled()) return;
        polyplusemojis$layout();
        if (polyplusemojis$picker.mouseClicked(mouseX, mouseY, KeyCodes.mouseFromLegacy(button), Screen.isShiftDown(), this::polyplusemojis$insertEmoji)) ci.cancel();
    }

    @Inject(method = "handleMouse", at = @At("HEAD"), cancellable = true)
    private void polyplusemojis$mouseScrolled(CallbackInfo ci) {
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || chatField == null || !EmojiRegistry.enabled()) return;
        int mouseX = Mouse.getEventX() * this.width / this.minecraft.width;
        int mouseY = this.height - Mouse.getEventY() * this.height / this.minecraft.height - 1;
        polyplusemojis$layout();
        if (polyplusemojis$picker.mouseScrolled(mouseX, mouseY, wheel)) ci.cancel();
    }

    @Unique
    private void polyplusemojis$insertEmoji(String alias) {
        String value = chatField.getText();
        int cursor = Math.min(chatField.getCursor(), value.length());
        String insert = ":" + alias + ":";
        chatField.setText(value.substring(0, cursor) + insert + value.substring(cursor));
        chatField.setCursor(cursor + insert.length());
    }
}
*///?}
