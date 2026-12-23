package com.zacmods.magicsack.smoketest;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/**
 * Development only, never in the released jar. The test itself is in {@link SmokeTestClient}.
 *
 * <p>The boot test also loads this mod on its dedicated server (runSmoketestServer), so the world is saved
 * with the same mods the client has; otherwise Forge stops at a "back up this world?" screen. It does
 * nothing there, and this class mentions no client-only classes, which Forge won't load on a server.
 */
@Mod(SmokeTest.MOD_ID)
public class SmokeTest {
	public static final String MOD_ID = "magicsack_smoketest";

	public SmokeTest() {
		if (FMLEnvironment.dist == Dist.CLIENT) {
			SmokeTestClient.init();
		}
	}
}
