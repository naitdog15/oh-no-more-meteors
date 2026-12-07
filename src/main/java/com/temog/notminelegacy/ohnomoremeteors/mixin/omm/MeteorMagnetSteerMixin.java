package com.temog.notminelegacy.ohnomoremeteors.mixin.omm;

import com.temog.notminelegacy.ohnomoremeteors.fix.OmmFixes;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetMeteorField;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetMeteorSteering;
import com.temog.notminelegacy.ohnomoremeteors.meteor.MeteorEvents;
import com.temog.notminelegacy.ohnomoremeteors.meteor.kitty.KomitKitty;
import me.emafire003.dev.ohmymeteors.entities.MeteorProjectileEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Charged Meteoric Magnet blocks bend the path of falling meteors (see {@link MagnetMeteorSteering}). Runs at the end
 * of every second server tick of a meteor that has not touched a block yet, and only while the level has a charged
 * block, or for a meteor already claimed by one. Scatter children and Komit Kitty meteors are left alone.
 */
@Mixin(MeteorProjectileEntity.class)
public abstract class MeteorMagnetSteerMixin {

    @Shadow(remap = false)
    protected boolean exploded;

    @Shadow(remap = false)
    protected Vec3 explosionPos;

    @Shadow(remap = false)
    protected boolean isScatterMeteor;

    @Inject(method = "tick()V", at = @At("TAIL"), require = 1)
    private void onmm$magnetSteer(CallbackInfo ci) {
        MeteorProjectileEntity self = (MeteorProjectileEntity) (Object) this;
        if (this.exploded || this.explosionPos != null || this.isScatterMeteor || (self.tickCount & 1) != 0
                || self.isRemoved() || !(self.level() instanceof ServerLevel level)) {
            return;
        }
        try {
            boolean started = self.getPersistentData().contains(MagnetMeteorSteering.NBT_MODE);
            if ((!started && MagnetMeteorField.isEmpty(level)) || KomitKitty.isKitty(self) || !MeteorEvents.isOmmMeteor(self)) {
                return;
            }
            MagnetMeteorSteering.steer(self);
        } catch (RuntimeException | LinkageError ex) {
            OmmFixes.warnOnce("magnetMeteorSteer", "Meteoric Magnet meteor steering failed; meteors keep their normal path.", ex);
        }
    }
}
