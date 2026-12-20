package com.xxsx.earth.physics.compat;

import com.xxsx.earth.lore.api.LoreApi;
import com.xxsx.earth.lore.api.LoreMachines;
import com.xxsx.earth.lore.data.LoreText;
import com.xxsx.earth.lore.registry.LoreContent;
import com.xxsx.earth.physics.PhysicalLoreIntegration;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Isolated optional Earth: Lore bridge loaded ONLY via reflection when earth_lore is present.
 */
public final class PhysicalLoreCompat implements PhysicalLoreIntegration.LoreHooks {
    public PhysicalLoreCompat() {}

    @Override
    public boolean knows(ServerPlayer sp, Identifier nodeId) {
        return LoreApi.knows(sp, nodeId);
    }

    @Override
    public boolean canRead(ServerPlayer sp, Identifier contentId) {
        return !LoreApi.check(sp, contentId).locked();
    }

    @Override
    public boolean isMachineLocked(BlockEntity be, Block block) {
        return LoreMachines.check(be, block).locked();
    }

    @Override
    public void setMachineOwner(BlockEntity be, ServerPlayer sp) {
        LoreMachines.setOwner(be, sp);
    }

    @Override
    public ItemStack makeResearchNote(Identifier nodeId, String author) {
        ItemStack note = new ItemStack(LoreContent.RESEARCH_NOTES.get(), 1);
        Identifier disc = Identifier.fromNamespaceAndPath("earth_lore", "physics");
        note.set(LoreContent.LORE_TEXT.get(),
                new LoreText(List.of(nodeId), disc, LoreText.FORM_NOTES, Optional.empty(), author, 1));
        return note;
    }
}
