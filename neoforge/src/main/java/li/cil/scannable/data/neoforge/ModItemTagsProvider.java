/* SPDX-License-Identifier: MIT */

package li.cil.scannable.data.neoforge;

import li.cil.scannable.api.API;
import li.cil.scannable.common.item.Items;
import li.cil.scannable.common.tags.ItemTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.ItemTagsProvider;

import java.util.concurrent.CompletableFuture;

public final class ModItemTagsProvider extends ItemTagsProvider {
    public ModItemTagsProvider(final PackOutput output, final CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, lookupProvider, API.MOD_ID);
    }

    @Override
    protected void addTags(final HolderLookup.Provider provider) {
        tag(ItemTags.MODULES).add(
            Items.BLANK_MODULE.getKey(),
            Items.RANGE_MODULE.getKey(),
            Items.ENTITY_MODULE.getKey(),
            Items.FRIENDLY_ENTITY_MODULE.getKey(),
            Items.HOSTILE_ENTITY_MODULE.getKey(),
            Items.BLOCK_MODULE.getKey(),
            Items.COMMON_ORES_MODULE.getKey(),
            Items.RARE_ORES_MODULE.getKey(),
            Items.FLUID_MODULE.getKey(),
            Items.CHEST_MODULE.getKey()
        );
    }
}
