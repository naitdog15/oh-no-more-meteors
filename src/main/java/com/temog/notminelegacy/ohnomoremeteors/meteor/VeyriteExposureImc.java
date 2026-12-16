package com.temog.notminelegacy.ohnomoremeteors.meteor;

import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.InterModComms;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.InterModProcessEvent;

/**
 * Receives the IMC {@value #IMC_METHOD} sent to "ohnomoremeteors". Once any such message has arrived, another mod
 * applies the Veyrite exposure effect itself and {@link VeyritePoison} stops applying Poison. Without the message
 * nothing changes. The flag is set during mod loading and only read afterwards.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class VeyriteExposureImc {

    /** IMC method name. */
    public static final String IMC_METHOD = "veyrite_exposure_external";

    private static volatile boolean external;

    private VeyriteExposureImc() {
    }

    @SubscribeEvent
    public static void onImc(InterModProcessEvent event) {
        long count = InterModComms.getMessages(OhNoMoreMeteors.MODID, IMC_METHOD::equals).count();
        if (count > 0) {
            external = true;
            OhNoMoreMeteors.LOGGER.info("[ohnomoremeteors] Veyrite exposure is applied by another mod; Poison from Veyrite is off.");
        }
    }

    /** True when another mod announced it applies the Veyrite exposure effect. */
    public static boolean isExternal() {
        return external;
    }
}
