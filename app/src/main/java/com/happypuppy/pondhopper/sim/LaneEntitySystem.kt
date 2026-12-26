package com.happypuppy.pondhopper.sim

import kotlin.math.abs

/**
 * Pure-Kotlin system advancing horizontal traffic, river platforms, diving turtles,
 * alligators, snakes, otters, Lady Frog, and transient pickups.
 */
object LaneEntitySystem {

    const val ALLIGATOR_CLOSED_DURATION = 2.4f
    const val ALLIGATOR_OPEN_DURATION = 1.3f

    const val BAY_CROC_PEEK_DURATION = 0.85f
    const val BAY_CROC_SNAP_DURATION = 1.40f

    const val FLY_DURATION = 5.5f
    const val DRAGONFLY_DURATION = 6.5f
    const val CLOCK_BEETLE_DURATION = 7.0f

    fun step(
        dt: Float,
        config: StageConfig,
        entities: MutableList<LaneEntity>,
        bays: MutableList<HomeBayState>,
        medianSnake: SnakeHazard,
        logSnake: SnakeHazard,
        otter: OtterHazard,
        ladyFrog: LadyFrogRider,
        fly: BonusFly,
        dragonfly: BonusDragonfly,
        clockBeetle: BonusClockBeetle,
        rng: SplitMix64,
        eventsOut: MutableList<SimEvent>,
    ) {
        stepLaneEntities(dt, entities, eventsOut)
        stepBayCrocs(dt, config, bays, rng)
        stepMedianSnake(dt, config, medianSnake)
        stepLogSnake(dt, config, entities, logSnake)
        stepOtter(dt, config, entities, otter, rng)
        stepLadyFrog(dt, entities, ladyFrog)
        stepFly(dt, bays, fly, rng)
        stepDragonfly(dt, config, dragonfly, rng)
        stepClockBeetle(dt, config, clockBeetle, rng)
    }

    private fun stepLaneEntities(
        dt: Float,
        entities: MutableList<LaneEntity>,
        eventsOut: MutableList<SimEvent>,
    ) {
        for (i in 0 until entities.size) {
            val e = entities[i]
            e.x += e.speed * dt
            if (e.speed > 0f && e.x > PondLayout.WRAP_MAX) {
                e.x -= PondLayout.WRAP_SPAN
            } else if (e.speed < 0f && e.x < PondLayout.WRAP_MIN) {
                e.x += PondLayout.WRAP_SPAN
            }

            if (e.canDive) {
                val cycle = StageCatalog.diveCycleDuration(e.diveSurfaceDuration)
                val prevState = e.diveState
                e.diveTimer = (e.diveTimer + dt) % cycle
                val nextState = StageCatalog.computeDiveState(e.diveTimer, e.diveSurfaceDuration)
                e.diveState = nextState
                if (prevState == DiveState.SURFACE && nextState == DiveState.WARN_BUBBLES) {
                    eventsOut.add(SimEvent.TurtleBubble)
                }
            }

            if (e.canOpenJaw) {
                val cycle = ALLIGATOR_CLOSED_DURATION + ALLIGATOR_OPEN_DURATION
                e.jawTimer = (e.jawTimer + dt) % cycle
                e.jawOpen = e.jawTimer >= ALLIGATOR_CLOSED_DURATION
            }
        }
    }

    private fun stepBayCrocs(
        dt: Float,
        config: StageConfig,
        bays: MutableList<HomeBayState>,
        rng: SplitMix64,
    ) {
        if (!config.enableBayCroc) {
            for (i in 0 until bays.size) {
                val bay = bays[i]
                bay.crocState = BayCrocState.HIDDEN
                bay.crocTimer = 0f
            }
            return
        }

        var anyActive = false
        for (i in 0 until bays.size) {
            val bay = bays[i]
            if (bay.occupied && bay.crocState != BayCrocState.HIDDEN) {
                bay.crocState = BayCrocState.HIDDEN
                bay.crocTimer = 0f
            }
            if (bay.crocState != BayCrocState.HIDDEN) {
                anyActive = true
                bay.crocTimer -= dt
                if (bay.crocTimer <= 0f) {
                    when (bay.crocState) {
                        BayCrocState.PEEK_SAFE -> {
                            bay.crocState = BayCrocState.SNAP_OPEN
                            bay.crocTimer = BAY_CROC_SNAP_DURATION
                        }
                        BayCrocState.SNAP_OPEN -> {
                            bay.crocState = BayCrocState.HIDDEN
                            bay.crocTimer = rng.range(4.0f, 7.5f)
                        }
                        BayCrocState.HIDDEN -> Unit
                    }
                }
            }
        }

        if (!anyActive) {
            // Tick cooldown on bay 0's timer as shared scheduler
            val host = bays[0]
            host.crocTimer -= dt
            if (host.crocTimer <= 0f) {
                var eligibleCount = 0
                for (i in 0 until bays.size) {
                    val bay = bays[i]
                    if (!bay.occupied && !bay.hasFly) eligibleCount++
                }
                if (eligibleCount > 0) {
                    var targetIdx = rng.nextInt(eligibleCount)
                    for (i in 0 until bays.size) {
                        val bay = bays[i]
                        if (!bay.occupied && !bay.hasFly) {
                            if (targetIdx == 0) {
                                bay.crocState = BayCrocState.PEEK_SAFE
                                bay.crocTimer = BAY_CROC_PEEK_DURATION
                                break
                            }
                            targetIdx--
                        }
                    }
                }
                if (host.crocState == BayCrocState.HIDDEN) {
                    host.crocTimer = rng.range(4.5f, 8.0f)
                }
            }
        }
    }

    private fun stepMedianSnake(dt: Float, config: StageConfig, snake: SnakeHazard) {
        if (!config.enableMedianSnake) {
            snake.active = false
            return
        }
        snake.active = true
        snake.row = PondLayout.ROW_MEDIAN
        snake.animTimer += dt
        snake.x += snake.dir * snake.speed * dt
        if (snake.x >= 516f) {
            snake.x = 516f
            snake.dir = -1f
        } else if (snake.x <= 24f) {
            snake.x = 24f
            snake.dir = 1f
        }
    }

    private fun stepLogSnake(
        dt: Float,
        config: StageConfig,
        entities: List<LaneEntity>,
        snake: SnakeHazard,
    ) {
        if (!config.enableLogSnake) {
            snake.active = false
            return
        }
        val host = findEntityById(entities, snake.hostEntityId)
            ?: findEntityByRowAndKind(entities, 9, EntityKind.LOG_LONG)
        if (host == null) {
            snake.active = false
            return
        }
        snake.active = true
        snake.hostEntityId = host.id
        snake.row = host.row
        snake.animTimer += dt
        val maxOffset = (host.width * 0.5f - 28f).coerceAtLeast(16f)
        snake.localOffset += snake.dir * 38f * dt
        if (snake.localOffset >= maxOffset) {
            snake.localOffset = maxOffset
            snake.dir = -1f
        } else if (snake.localOffset <= -maxOffset) {
            snake.localOffset = -maxOffset
            snake.dir = 1f
        }
        snake.x = host.x + snake.localOffset
    }

    private fun stepOtter(
        dt: Float,
        config: StageConfig,
        entities: List<LaneEntity>,
        otter: OtterHazard,
        rng: SplitMix64,
    ) {
        if (!config.enableOtter) {
            otter.active = false
            return
        }
        otter.active = true
        otter.row = 8
        otter.animTimer += dt
        otter.x += otter.speed * dt
        if (otter.speed > 0f && otter.x > PondLayout.WRAP_MAX) {
            otter.x -= PondLayout.WRAP_SPAN
        } else if (otter.speed < 0f && otter.x < PondLayout.WRAP_MIN) {
            otter.x += PondLayout.WRAP_SPAN
        }
        // Keep otter out of the middle of short logs so it ambushes near edges
        for (i in 0 until entities.size) {
            val e = entities[i]
            if (e.row == otter.row && e.kind == EntityKind.LOG_SHORT) {
                val dist = otter.x - e.x
                if (abs(dist) < e.width * 0.35f) {
                    val push = if (dist >= 0f) e.width * 0.38f else -e.width * 0.38f
                    otter.x = e.x + push
                }
            }
        }
        // Gently bias speed slightly faster than log lane so it stalks edges
        if (abs(otter.speed) < 65f) {
            otter.speed = if (rng.nextFloat() > 0.5f) 78f else -78f
        }
    }

    private fun stepLadyFrog(
        dt: Float,
        entities: List<LaneEntity>,
        ladyFrog: LadyFrogRider,
    ) {
        if (!ladyFrog.active) return
        val host = findEntityById(entities, ladyFrog.hostEntityId)
        if (host == null) {
            ladyFrog.active = false
            return
        }
        ladyFrog.hopTimer += dt
        if (ladyFrog.hopTimer >= 1.35f) {
            ladyFrog.hopTimer = 0f
            val limit = (host.width * 0.5f - 24f).coerceAtLeast(18f)
            ladyFrog.localOffset += ladyFrog.hopDir * 30f
            if (ladyFrog.localOffset >= limit) {
                ladyFrog.localOffset = limit
                ladyFrog.hopDir = -1f
            } else if (ladyFrog.localOffset <= -limit) {
                ladyFrog.localOffset = -limit
                ladyFrog.hopDir = 1f
            }
        }
        ladyFrog.row = host.row
        ladyFrog.x = host.x + ladyFrog.localOffset
    }

    private fun stepFly(
        dt: Float,
        bays: MutableList<HomeBayState>,
        fly: BonusFly,
        rng: SplitMix64,
    ) {
        if (fly.active) {
            fly.ttl -= dt
            val bay = bays.getOrNull(fly.bayIndex)
            if (fly.ttl <= 0f || bay == null || bay.occupied || bay.crocState != BayCrocState.HIDDEN) {
                if (bay != null) bay.hasFly = false
                fly.active = false
                fly.bayIndex = -1
                fly.cooldown = rng.range(4.0f, 7.0f)
            }
        } else {
            fly.cooldown -= dt
            if (fly.cooldown <= 0f) {
                var eligibleCount = 0
                for (i in 0 until bays.size) {
                    val b = bays[i]
                    if (!b.occupied && b.crocState == BayCrocState.HIDDEN) eligibleCount++
                }
                if (eligibleCount > 0) {
                    var targetIdx = rng.nextInt(eligibleCount)
                    for (i in 0 until bays.size) {
                        val bay = bays[i]
                        if (!bay.occupied && bay.crocState == BayCrocState.HIDDEN) {
                            if (targetIdx == 0) {
                                bay.hasFly = true
                                fly.active = true
                                fly.bayIndex = bay.index
                                fly.ttl = FLY_DURATION
                                break
                            }
                            targetIdx--
                        }
                    }
                } else {
                    fly.cooldown = 2.0f
                }
            }
        }
    }

    private fun stepDragonfly(
        dt: Float,
        config: StageConfig,
        dragonfly: BonusDragonfly,
        rng: SplitMix64,
    ) {
        if (!config.enableDragonfly) {
            dragonfly.active = false
            return
        }
        if (dragonfly.active) {
            dragonfly.ttl -= dt
            dragonfly.bobTimer += dt
            if (dragonfly.ttl <= 0f) {
                dragonfly.active = false
                dragonfly.cooldown = rng.range(7.0f, 11.5f)
            }
        } else {
            dragonfly.cooldown -= dt
            if (dragonfly.cooldown <= 0f) {
                dragonfly.active = true
                dragonfly.row = PondLayout.ROW_RIVER_FIRST + rng.nextInt(5)
                dragonfly.x = PondLayout.colCenterX(2 + rng.nextInt(PondLayout.COLS - 4))
                dragonfly.ttl = DRAGONFLY_DURATION
                dragonfly.bobTimer = 0f
            }
        }
    }

    private fun stepClockBeetle(
        dt: Float,
        config: StageConfig,
        beetle: BonusClockBeetle,
        rng: SplitMix64,
    ) {
        if (!config.enableClockBeetle) {
            beetle.active = false
            return
        }
        if (beetle.active) {
            beetle.ttl -= dt
            if (beetle.ttl <= 0f) {
                beetle.active = false
                beetle.cooldown = rng.range(8.5f, 13.0f)
            }
        } else {
            beetle.cooldown -= dt
            if (beetle.cooldown <= 0f) {
                beetle.active = true
                beetle.x = PondLayout.colCenterX(1 + rng.nextInt(PondLayout.COLS - 2))
                beetle.ttl = CLOCK_BEETLE_DURATION
            }
        }
    }

    private fun findEntityById(entities: List<LaneEntity>, id: Int): LaneEntity? {
        for (i in 0 until entities.size) {
            val e = entities[i]
            if (e.id == id) return e
        }
        return null
    }

    private fun findEntityByRowAndKind(entities: List<LaneEntity>, row: Int, kind: EntityKind): LaneEntity? {
        for (i in 0 until entities.size) {
            val e = entities[i]
            if (e.row == row && e.kind == kind) return e
        }
        return null
    }
}
