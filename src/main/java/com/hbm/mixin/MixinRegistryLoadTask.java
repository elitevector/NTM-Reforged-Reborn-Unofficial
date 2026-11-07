// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.mixin;

import com.hbm.world.feature.Stratum3DConfig;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * backport: 26.x RegistryLoadTask.validateRegistry (RegistryValidator.validate per loaded
 * registry) is 1.21.1 RegistryDataLoader.load's per-loader lambda, which freezes each loaded
 * registry inside {@code try { registry.freeze(); } catch (Exception e) { errors.put(key, e); }}
 * (both the resource and the network load). The stratum domain check runs after a successful
 * freeze, so a clash fails the load like 26.x.
 *
 * <p>backport-fix: BF-140 the check used to wrap the freeze call inside the synthetic
 * {@code lambda$load$6(Map, Loader)}. Hybrid servers (Youer: Paper's registry conversions are
 * captured by that lambda) change the lambda's parameters and numbering, and the required mixin
 * failed to apply: the game did not start. It now wraps {@link MappedRegistry#freeze()} itself:
 * only a real freeze (not an already frozen registry) of configured_feature is checked, and the
 * clashes are thrown as one exception, which the loader's catch puts into the same error map.
 * Loaded data and worlds are untouched; only the place of the check moved.
 */
@Mixin(MappedRegistry.class)
public abstract class MixinRegistryLoadTask<T> {
    @Shadow private boolean frozen;

    @WrapMethod(method = "freeze")
    private Registry<T> hbm$validateStratumDomains(Operation<Registry<T>> original) {
        boolean freezing = !this.frozen;
        Registry<T> result = original.call();
        Registry<T> self = (Registry<T>) (Object) this;
        if (freezing && Registries.CONFIGURED_FEATURE.equals(self.key())) {
            Map<ResourceKey<?>, Exception> errors = new LinkedHashMap<>();
            Stratum3DConfig.validateRegistry(self, errors);
            if (!errors.isEmpty())
                throw new IllegalStateException(errors.entrySet().stream()
                        .map(e -> e.getKey().location() + ": " + e.getValue().getMessage())
                        .collect(Collectors.joining("; ", "Stratum noise domain clashes: ", "")));
        }
        return result;
    }
}
