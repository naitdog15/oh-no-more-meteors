package com.temog.notminelegacy.ohnomoremeteors.mixin.omm;

import com.temog.notminelegacy.ohnomoremeteors.fix.OmmFixes;
import com.temog.notminelegacy.ohnomoremeteors.fix.StructureDepth;
import com.temog.notminelegacy.ohnomoremeteors.meteor.FluidLanding;
import com.temog.notminelegacy.ohnomoremeteors.meteor.MeteorVariant;
import me.emafire003.dev.ohmymeteors.entities.MeteorProjectileEntity;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ommFixes.fixStructureDepth. OMM's detonateWithStructure / detonateWithStructureOnlyAir blast the crater with
 * detonateSimple() and only then pick the structure position by walking down to the crater floor. This reads the cube
 * before the blast (HEAD of the two structure methods) and, when detonateSimple() returns, puts back what the blast
 * removed below a shallow bowl, so the walk ends on a shallow floor and the structure stands on the surface.
 *
 * Skipped for this add-on's own variants (they never get here: MeteorProjectileEntityMixin lands them), for Komit
 * Kitty, and for Building Bridges' Sky Stone meteors (their site is built into the blast hole on purpose).
 */
@Mixin(value = MeteorProjectileEntity.class, remap = false)
public abstract class MeteorStructureDepthMixin {

    @Unique
    private StructureDepth.Snapshot onmm$depthSnapshot;

    /** Kept after the restore so the exposure pass can run once OMM has built its structure. */
    @Unique
    private StructureDepth.Snapshot onmm$exposeSnapshot;

    @Inject(method = "detonateWithStructure()V", at = @At("HEAD"), remap = false, require = 1)
    private void onmm$captureStructure(CallbackInfo ci) {
        onmm$capture();
    }

    @Inject(method = "detonateWithStructureOnlyAir()V", at = @At("HEAD"), remap = false, require = 1)
    private void onmm$captureStructureOnlyAir(CallbackInfo ci) {
        onmm$capture();
    }

    @Inject(method = "detonateSimple()V", at = @At("RETURN"), remap = false, require = 1)
    private void onmm$capCrater(CallbackInfo ci) {
        StructureDepth.Snapshot snap = this.onmm$depthSnapshot;
        this.onmm$depthSnapshot = null;
        if (snap == null) {
            return;
        }
        this.onmm$exposeSnapshot = snap;
        MeteorProjectileEntity self = (MeteorProjectileEntity) (Object) this;
        try {
            if (self.level() instanceof ServerLevel level) {
                StructureDepth.restore(level, snap);
            }
        } catch (RuntimeException | LinkageError ex) {
            OmmFixes.warnOnce("fixStructureDepth", "The structure depth fix failed; OMM keeps its normal crater.", ex);
        }
    }

    @Inject(method = {"detonateWithStructure()V", "detonateWithStructureOnlyAir()V"}, at = @At("RETURN"), remap = false, require = 1)
    private void onmm$forget(CallbackInfo ci) {
        this.onmm$depthSnapshot = null;
        // The structure is built now (synchronously, after the blast): dig the crater down to the top of the cluster so it sits exposed.
        StructureDepth.Snapshot snap = this.onmm$exposeSnapshot;
        this.onmm$exposeSnapshot = null;
        if (snap == null) {
            return;
        }
        MeteorProjectileEntity self = (MeteorProjectileEntity) (Object) this;
        try {
            if (self.level() instanceof ServerLevel level) {
                StructureDepth.expose(level, snap, self.getSize());
            }
        } catch (RuntimeException | LinkageError ex) {
            OmmFixes.warnOnce("exposeCluster", "The cluster exposure pass failed; OMM keeps its normal crater and structure.", ex);
        }
    }

    @Unique
    private void onmm$capture() {
        this.onmm$depthSnapshot = null;
        MeteorProjectileEntity self = (MeteorProjectileEntity) (Object) this;
        try {
            if (!(self.level() instanceof ServerLevel level) || self.level().isClientSide()) {
                return;
            }
            if (MeteorVariant.fromEntity(self) != null || FluidLanding.isAe2Claim(self)) {
                return;
            }
            this.onmm$depthSnapshot = StructureDepth.capture(level, self.position(), self.getSize());
        } catch (RuntimeException | LinkageError ex) {
            this.onmm$depthSnapshot = null;
            OmmFixes.warnOnce("fixStructureDepth", "The structure depth fix could not read the impact area; OMM keeps its normal crater.", ex);
        }
    }
}
