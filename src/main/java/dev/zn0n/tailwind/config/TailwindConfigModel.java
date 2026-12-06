package dev.zn0n.tailwind.config;

import dev.zn0n.tailwind.Tailwind;
import io.wispforest.owo.config.annotation.*;

@Config(wrapperName = "TailwindConfig", name = "tailwind")
@Modmenu(modId = Tailwind.MOD_ID)
@SuppressWarnings("unused")
public class TailwindConfigModel {
    @Nest public Scenery scenery = new Scenery();
    @Nest public Snow snow = new Snow();

    public static class Scenery {
        public boolean limitTerrainGraphUpdates = true;
    }

    public static class Snow {
        public boolean noSnow = false;
        public boolean useWatheSnow = false;
        public boolean ribbons = true;

        @SectionHeader("snow.particles")
        @RangeConstraint(min = 0, max = 200) public int insideParticlesPerTick = 50;
        @RangeConstraint(min = 0, max = 200) public int outsideParticlesPerTick = 100;
        @RangeConstraint(min = 1, max = 48) public float particleLead = 17.0f;
        @RangeConstraint(min = 1, max = 24) public float particleRadius = 6.0f;
        @RangeConstraint(min = 0.1, max = 8) public float particleSpeed = 2.0f;
        @RangeConstraint(min = 0, max = 40) public int particleFadeInTicks = 5;

        @SectionHeader("snow.ribbons")
        @RangeConstraint(min = 0, max = 12) public int insideLayers = 3;
        @RangeConstraint(min = 0.1, max = 32) public float insideDistance = 0.1f;
        @RangeConstraint(min = 0.1, max = 16) public float insideSpacing = 5.5f;
        @RangeConstraint(min = 0, max = 12) public int outsideLayers = 2;
        @RangeConstraint(min = 0.1, max = 64) public float outsideDistance = 3.0f;
        @RangeConstraint(min = 0.1, max = 32) public float outsideSpacing = 4f;
        @RangeConstraint(min = 0, max = 1) public float ribbonOpacity = 0.65f;
        @RangeConstraint(min = 0, max = 8) public float ribbonSpeed = 1.65f;
        @RangeConstraint(min = 8, max = 128) public int ribbonRange = 40;
        @RangeConstraint(min = 1, max = 60) public int transitionTicks = 10;
        @RangeConstraint(min = 0, max = 8) public float hullPadding = 0.25f;
        @SectionHeader("snow.ribbons.debug")
        public boolean emissiveSnowRibbons = false;
        public boolean showSnowRibbonDebugTexture = false;
    }
}
