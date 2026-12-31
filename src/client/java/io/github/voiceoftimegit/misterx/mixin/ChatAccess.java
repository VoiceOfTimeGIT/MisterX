package io.github.voiceoftimegit.misterx.mixin;

import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChatComponent.class)
public interface ChatAccess {
    @Accessor("allMessages")
    List<GuiMessage> misterx$messages();

    @Invoker("refreshTrimmedMessages")
    void misterx$refresh();
}
