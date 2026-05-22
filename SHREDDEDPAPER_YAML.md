# shreddedpaper.yml

```yaml

# Multithreading settings
multithreading:

  # The number of threads to use for ticking chunks. `-1` defaults to the number
  # of available processors subtract one, or 1, whichever is larger.
  # Set to `1` to essentially disable multi-threading.
  thread-count: -1
  
  # The size of a region in chunks. Chunks are grouped into regions when
  # ticking, and neighbouring regions are locked so any changes into the
  # neighbouring region do not step on other threads.
  # The larger the value, the more performant the server will be, but the more
  # likely the work is not evenly distributed between threads. Too small, and
  # threads may accidentally try accessing chunks of another thread.
  # A minimum of 8 chunks is recommended, as lightning rods have the largest
  # search radius at 8 chunks.
  # Must be a power of 2.
  region-size: 8
  
  # Whether to run plugins' code without 'folia-supported: true' in sync. This
  # will give unsupported plugins a better chance of working, but is not
  # guaranteed. If false, or if the plugin is supported, all the plugin's code
  # will run asynchronously in the ticking region worker threads.
  run-unsupported-plugins-in-sync: true
  
  # Can unsupported plugins modify blocks/entities/etc from the global scheduler
  # This will be false if there are multiple servers as tasks in the global
  # scheduler do not have the required region locks. These locks aren't needed
  # for single server instances.
  allow-unsupported-plugins-to-modify-chunks-via-global-scheduler: true

# Event-related performance toggles
events:

  # PlayerMoveEvent behavior. These settings are Bukkit-observable and exist for
  # performance at scale.
  player-move-event:
    # Fire Bukkit PlayerMoveEvent only when block coordinates change.
    block-only: true

# Mojang profile / name -> UUID lookup behavior
profiles:

  # Avoid blocking Mojang lookups on the main tick thread. On cache miss, returns
  # a fast fallback and (optionally) schedules an async prefetch to fill caches.
  non-blocking-name-to-uuid-lookups: true

  # Schedule async prefetches on cache miss (deduped + cooldown).
  async-prefetch: true

  # Cooldown per name (seconds) before another async prefetch attempt.
  prefetch-cooldown-seconds: 60

# Vanilla feature disables intended for prison servers
vanilla-features:

  # Make vanilla enchantments inert (no applying, ticking, combat effects, etc).
  disable-enchantments: true

  # Disable advancements/criteria triggers entirely.
  disable-advancements: true

  # Disable statistic awards/resets entirely.
  disable-statistics: true

# Tick hotspot optimizations
tick-optimizations:

  # Amortize stale ticket purging work instead of scanning all sections every
  # tick. This spreads work across multiple ticks while keeping expiry correct.
  ticket-purge-interval: 40
  ticket-purge-max-sections-per-tick: 8

  # How often to run inside-block intersection checks (1 = every tick).
  inside-block-check-interval: 1

  # Container sync optimizations
  container-fast-broadcast: true
  container-dirty-broadcast: true
  container-full-compare-interval-ticks: 20
  container-full-remote-resync-interval-ticks: 20
  container-dirty-fallback-fullscan-interval-ticks: 40

  # Simple generic chest fast lane (reduces sync churn for basic inventories).
  generic-chest-fast-lane: true
  generic-chest-broadcast-interval-ticks: 4
  generic-chest-full-compare-interval-ticks: 40

# ShreddedPaper's general optimizations settings
optimizations:

  # Check entity activation range less often. Spigot does this every tick
  # unnecessarily. Set to '0' to disable.
  entity-activation-check-frequency: 20

  # Disable Bukkit's vanish api. Set to 'true' to increase performance. This
  # will break plugins using this api.
  disable-vanish-api: false

  # Disable the locator bar and Minecraft's waypoint system. This is horribly
  # inefficient at large player counts, set to 'true' to increase performance.
  # Warning: Doing `/gamerule locator_bar false` does NOT increase performance.
  # The locator bar must be disabled internally in this config to have an
  # impact on performance.
  disable-locator-bar: true

  # Don't wake up the event loop thread when not flushing packets. Set to
  # 'true' to increase performance.
  use-lazy-execute-when-not-flushing: true

  # Flush the players' connection queues in parallel. Set to 'true' to increase
  # performance.
  flush-queue-in-parallel: true

  # Process the track queue in parallel. Set to 'true' to increase performance.
  process-track-queue-in-parallel: true

  # Maximum number of players to render each entity to.
  maximum-trackers-per-entity: 500

  # Allow 'shreddedpaper.maximumtrackerbypass' to bypass the tracker cap above.
  # This is disabled by default because OP/admin wildcard permissions can turn a
  # single staff login into a large tracker fan-out spike.
  allow-maximum-tracker-bypass-permission: false

  # How often (in ticks) to do a full tracker update per entity. The vanilla
  # default is '1'.
  tracker-full-update-frequency: 20

  # Cache full chunk packets so that we aren't recreating them every time the
  # same chunk is sent to a new player. Useful when lots of players are in the
  # same area.
  chunk-packet-caching:
    enabled: true

    # How long to keep the cached packets in ticks. Cached packets automatically
    # expire if the chunk is modified.
    expire-after: 1200

    # Use soft references for the cached packets. This will mean the garbage
    # collector will reclaim the memory before an OutOfMemoryError occurs,
    # but will leave the cache alive as long as possible.
    # Set to 'false' to use weak references, which will be collected by the
    # garbage collector much sooner than soft references.
    use-soft-references: true

```

Notes:
- `optimizations.purge-stale-tickets-frequency` was replaced by `tick-optimizations.ticket-purge-interval` and is automatically migrated on first load (only if the new key is missing).
