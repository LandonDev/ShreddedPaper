package io.multipaper.shreddedpaper.config;

import io.papermc.paper.configuration.ConfigurationPart;
import org.spongepowered.configurate.objectmapping.meta.Comment;

import java.util.List;

@SuppressWarnings({ "InnerClassMayBeStatic" })
public class ShreddedPaperConfiguration extends ConfigurationPart {

    public static final String HEADER = """
            This is the main configuration file for ShreddedPaper.
            There's quite alot to configure. Read the docs for more information.

            Docs: https://github.com/MultiPaper/ShreddedPaper/blob/main/SHREDDEDPAPER_YAML.md\s
            """;

    private static ShreddedPaperConfiguration instance;
    private static final ShreddedPaperConfiguration UNCONFIGURED_DEFAULTS = unconfiguredDefaults();

    public static ShreddedPaperConfiguration get() {
        return instance == null ? UNCONFIGURED_DEFAULTS : instance;
    }

    static void set(ShreddedPaperConfiguration instance) {
        ShreddedPaperConfiguration.instance = instance;
        if (instance != null && instance.packetOptimizations != null) {
            instance.packetOptimizations.stripEquipmentComponents = true;
        }
        STRIP_EQUIPMENT_COMPONENTS = true;
    }

    public static boolean STRIP_EQUIPMENT_COMPONENTS = true;

    private static ShreddedPaperConfiguration unconfiguredDefaults() {
        final ShreddedPaperConfiguration configuration = new ShreddedPaperConfiguration();
        configuration.vanillaFeatures.disableEnchantments = false;
        configuration.vanillaFeatures.disableAdvancements = false;
        configuration.vanillaFeatures.disableStatistics = false;
        return configuration;
    }

    public Multithreading multithreading = new Multithreading();

    public class Multithreading extends ConfigurationPart {

        public int threadCount = -1;
        public int regionSize = 8;
        public boolean runUnsupportedPluginsInSync = true;
        public boolean allowUnsupportedPluginsToModifyChunksViaGlobalScheduler = true;

    }

    public Events events = new Events();

    public class Events extends ConfigurationPart {

        public PlayerMoveEvent playerMoveEvent = new PlayerMoveEvent();

        public class PlayerMoveEvent extends ConfigurationPart {

            public boolean blockOnly = true;

        }

    }

    public Profiles profiles = new Profiles();

    public class Profiles extends ConfigurationPart {

        public boolean nonBlockingNameToUuidLookups = true;
        public boolean asyncPrefetch = true;
        public int prefetchCooldownSeconds = 60;

    }

    public VanillaFeatures vanillaFeatures = new VanillaFeatures();

    public class VanillaFeatures extends ConfigurationPart {

        public boolean disableEnchantments = true;
        public boolean disableAdvancements = true;
        public boolean disableStatistics = true;

    }

    public TickOptimizations tickOptimizations = new TickOptimizations();

    public class TickOptimizations extends ConfigurationPart {

        public boolean containerFastBroadcast = true;
        public boolean containerDirtyBroadcast = true;
        public int containerFullCompareIntervalTicks = 20;
        public int containerFullRemoteResyncIntervalTicks = 20;
        public int containerDirtyFallbackFullscanIntervalTicks = 40;

        public boolean genericChestFastLane = true;
        public int genericChestBroadcastIntervalTicks = 4;
        public int genericChestFullCompareIntervalTicks = 40;

        public int ticketPurgeInterval = 40;
        public int ticketPurgeMaxSectionsPerTick = 8;

        public int insideBlockCheckInterval = 1;

    }

    public PacketOptimizations packetOptimizations = new PacketOptimizations();

    public class PacketOptimizations extends ConfigurationPart {

        public boolean stripEquipmentComponents = true;

    }

    public Optimizations optimizations = new Optimizations();

    public class Optimizations extends ConfigurationPart {

        public int entityActivationCheckFrequency = 20;
        public boolean disableVanishApi = false;
        public boolean disableLocatorBar = true;
        public boolean useLazyExecuteWhenNotFlushing = true;
        public boolean processTrackQueueInParallel = true;
        public boolean flushQueueInParallel = true;
        public int maximumTrackersPerEntity = 500;
        public boolean allowMaximumTrackerBypassPermission = false;
        public long trackerFullUpdateFrequency = 20;
        public boolean writePlayerSavesAsync = true;
        public ChunkPacketCaching chunkPacketCaching = new ChunkPacketCaching();

        public class ChunkPacketCaching extends ConfigurationPart {

            public boolean enabled = true;
            public boolean useSoftReferences = true;
            public long expireAfter = 1200;

        }

    }


}
