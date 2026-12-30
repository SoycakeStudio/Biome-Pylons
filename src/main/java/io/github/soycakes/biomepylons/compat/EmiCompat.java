package io.github.soycakes.biomepylons.compat;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.stack.Comparison;
import dev.emi.emi.api.stack.EmiStack;
import io.github.soycakes.biomepylons.BiomePylons;
import io.github.soycakes.biomepylons.PylonItem;

/** Every type of pylon is an item of its own. */
@EmiEntrypoint
public class EmiCompat implements EmiPlugin {

    @Override
    public void register(EmiRegistry registry) {
        registry.setDefaultComparison(EmiStack.of(BiomePylons.ITEM.get()),
                Comparison.compareData(stack -> PylonItem.type(stack.getItemStack())));
    }
}
