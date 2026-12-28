# Core transformations by method
[简体中文](../zh-CN/sites.md) · [English](../en/sites.md)

This page audits methods in the release JAR. See [mechanisms](directions.md) for functionality. Multiple methods or builds can share a single ID. General passes and the seven 6.0 groups are included under previous sites.

## Identify the build

| ID | Paper build | Classes | Previous sites | New sites | Total sites | Extra skips |
|---|---|---|---|---|---|---|
| A | [1.21.11 #133](https://fill.papermc.io/v3/projects/paper/versions/1.21.11/builds/133) stable | 139 | 120 | 65 | 185 | 1 |
| B | [26.1.1 #29](https://fill.papermc.io/v3/projects/paper/versions/26.1.1/builds/29) alpha | 139 | 120 | 65 | 185 | 1 |
| C | [26.1.2 #74](https://fill.papermc.io/v3/projects/paper/versions/26.1.2/builds/74) stable | 139 | 120 | 65 | 185 | 1 |
| D | [26.2 #135](https://fill.papermc.io/v3/projects/paper/versions/26.2/builds/135) stable | 140 | 121 | 65 | 186 | 0 |
| E | [26.3 #278](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds/278) stable | 142 | 123 | 66 | 189 | 1 |
| F | [26.4 #71](https://fill.papermc.io/v3/projects/paper/versions/26.4/builds/71) alpha | 143 | 126 | 67 | 193 | 1 |
| G | [26.4.1 #74](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/74) alpha | 143 | 126 | 67 | 193 | 1 |
| H | [26.4.1 #90](https://fill.papermc.io/v3/projects/paper/versions/26.4.1/builds/90) beta | 143 | 126 | 67 | 193 | 1 |

Build links open Paper metadata. Match both version and build number, then look for the ID below. `A–H` includes all eight builds. Class names omit `net.minecraft.`. Identical class, method and target entries share a row. The last column counts substitutions in each listed build. Renamed methods such as `writeOld` and `writeSlow` have separate rows.

`/pulse core` reports changes on loaded classes that passed both input and output fingerprint checks. Excluding a group preserves every affected class in full. For example, excluding `wire` on H keeps two classes unchanged, including two enum loops and four horizontal loops in `RedstoneWireBlock` and one horizontal loop in `RedstoneWireEvaluator`. See [installation and exclusions](core.md) and [verification scope](compatibility.md).

## Check the general transformations

| ID | Enums | Horizontal | Events | Hash | Stream | General total |
|---|---|---|---|---|---|---|
| A | 36 | 32 | 28 | 5 | 3 | 104 |
| B | 36 | 32 | 28 | 5 | 3 | 104 |
| C | 36 | 32 | 28 | 5 | 3 | 104 |
| D | 36 | 32 | 28 | 6 | 3 | 105 |
| E | 37 | 33 | 28 | 6 | 3 | 107 |
| F | 37 | 36 | 28 | 6 | 3 | 110 |
| G | 37 | 36 | 28 | 6 | 3 | 110 |
| H | 37 | 36 | 28 | 6 | 3 | 110 |

## Entity AI · ai

Activity checks reuse memory lookups. Item sensing selects stable sorting or a heap by candidate count. See [entity decisions](brainpaths.md).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ai.Brain.activityRequirementsAreMet` | `oneLookup` | A–H | 1 |
| `world.entity.ai.sensing.NearestItemSensor.doTick` | `stableNearestItem` | A–H | 1 |

## Path reconstruction · path

Appending parents and reversing once reduces array shifts. See [path reconstruction](brainpaths.md).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.level.pathfinder.PathFinder.reconstructPath` | `appendThenReverse` | A–H | 1 |

## Collision geometry · collision

Deferred projections, a boolean sweep and final-point vector construction serve different queries. See [geometry and replay checks](collision.md).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.phys.AABB.clipPoint` | `deferred-projections` | A–H | 1 |
| `world.phys.AABB.collidedAlongVector` | `boolean-sweep` | A–H | 1 |
| `world.phys.shapes.VoxelShape.closestPointTo` | `final-vector-only` | A–H | 1 |

## Hopper transfers · hopper

Slot scans stop once the result is known. The receiver type narrows the cooldown check. See [hoppers and redstone](hopperwire.md).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.level.block.entity.HopperBlockEntity.getFullState` | `mixedSlots` | A–H | 1 |
| `world.level.block.entity.HopperBlockEntity.tryMoveInItem` | `receiverScan` | A–H | 1 |

## Redstone dust · wire

Conductor and connection results are reused. Capitalization of the block class changes across builds. See [hoppers and redstone](hopperwire.md).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.level.block.RedStoneWireBlock.getConnectionState` | `isolatedDot` | A–D | 1 |
| `world.level.block.RedstoneWireBlock.getConnectionState` | `isolatedDot` | E–H | 1 |
| `world.level.redstone.RedstoneWireEvaluator.getIncomingWireSignal` | `conductorDecision` | A–H | 1 |

## Chunk storage · chunk

These sites reduce work in packed array unpacking and palette re-encoding. See [codecs](networkio.md). The plugin configures [chunk scheduling](chunks.md) separately.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `util.SimpleBitStorage.unpack` | `Packed.constantShifts` | A–H | 1 |
| `world.level.chunk.PalettedContainer.reencodeContents` | `Palette.translation` | A–H | 1 |

## Network encoding · packet

These sites change variable-length integer encoding, length calculation and fixed-width bit set writes while retaining wire format. See [network encoding](networkio.md).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `network.FriendlyByteBuf.writeFixedBitSet` | `BitSet.exactWidth` | A–H | 1 |
| `network.VarInt.writeOld` | `VarInt.batch` | A | 1 |
| `network.VarInt.writeSlow` | `VarInt.batch` | B–H | 1 |
| `network.VarLong.getByteSize` | `VarLong.leadingZeros` | A–H | 1 |
| `network.VarLong.write` | `VarLong.batch` | A–H | 1 |

## Read-only enum loops · enum

Reviewed read-only loops reuse enum arrays to avoid repeated cloning.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ai.goal.BegGoal.playerHoldingInteresting` | `InteractionHand` | A–H | 1 |
| `world.entity.monster.Ghast$RandomFloatAroundGoal.isGoodTarget` | `Direction` | A–H | 1 |
| `world.entity.monster.Shulker.findAttachableSurface` | `Direction` | A–H | 1 |
| `world.level.biome.MobSpawnSettings.lambda$static$0` | `MobCategory` | E–H | 1 |
| `world.level.block.BaseCoralPlantTypeBlock.scanForWater` | `Direction` | A–H | 1 |
| `world.level.block.BaseFireBlock.isPortal` | `Direction` | E–H | 1 |
| `world.level.block.ConcretePowderBlock.touchesLiquid` | `Direction` | A–H | 1 |
| `world.level.block.CoralBlock.scanForWater` | `Direction` | A–H | 1 |
| `world.level.block.CrackingIceBlock.propagateMelting` | `Direction` | F–H | 1 |
| `world.level.block.CreakingHeartBlock.isSurroundedByLogs` | `Direction` | A–H | 1 |
| `world.level.block.DiodeBlock.neighborChanged` | `Direction` | A–H | 1 |
| `world.level.block.FireBlock.getIgniteOdds` | `Direction` | A–H | 1 |
| `world.level.block.FireBlock.getStateForPlacement` | `Direction` | A–H | 1 |
| `world.level.block.FireBlock.isValidFireLocation` | `Direction` | A–H | 1 |
| `world.level.block.FrostedIceBlock.fewerNeigboursThan` | `Direction` | A–H | 1 |
| `world.level.block.FrostedIceBlock.tick` | `Direction` | A–E | 1 |
| `world.level.block.LeavesBlock.updateDistance` | `Direction` | A–H | 1 |
| `world.level.block.MultifaceBlock.availableFaces` | `Direction` | A–H | 1 |
| `world.level.block.MultifaceBlock.unpack` | `Direction` | A–H | 1 |
| `world.level.block.RedStoneOreBlock.spawnParticles` | `Direction` | A–H | 1 |
| `world.level.block.RedStoneWireBlock.affectNeighborsAfterRemoval` | `Direction` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.checkCornerChangeAt` | `Direction` | A–D | 1 |
| `world.level.block.RedstoneTorchBlock.notifyNeighbors` | `Direction` | A–H | 1 |
| `world.level.block.RedstoneWireBlock.affectNeighborsAfterRemoval` | `Direction` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.checkCornerChangeAt` | `Direction` | E–H | 1 |
| `world.level.block.SculkSensorBlock.tryResonateVibration` | `Direction` | A–H | 1 |
| `world.level.block.entity.TheEndGatewayBlockEntity.getParticleAmount` | `Direction` | A–H | 1 |
| `world.level.block.piston.PistonStructureResolver.addBranchingBlocks` | `Direction` | A–H | 1 |
| `world.level.block.state.pattern.BlockPattern.find` | `Direction` | A–H | 2 |
| `world.level.gameevent.vibrations.VibrationSystem$Listener.isOccluded` | `Direction` | A–H | 1 |
| `world.level.levelgen.feature.AbstractOreFeature.checkNeighbors` | `Direction` | E–H | 1 |
| `world.level.levelgen.feature.BlueIceFeature.place` | `Direction` | A–H | 1 |
| `world.level.levelgen.feature.Feature.checkNeighbors` | `Direction` | A–D | 1 |
| `world.level.levelgen.feature.GlowstoneFeature.place` | `Direction` | A–D | 1 |
| `world.level.levelgen.feature.VinesFeature.place` | `Direction` | A–H | 1 |
| `world.level.levelgen.feature.treedecorators.CreakingHeartDecorator.lambda$place$0` | `Direction` | B–H | 1 |
| `world.level.levelgen.feature.treedecorators.CreakingHeartDecorator.lambda$place$2` | `Direction` | A | 1 |
| `world.level.levelgen.structure.structures.BuriedTreasurePieces$BuriedTreasurePiece.postProcess` | `Direction` | A–H | 1 |
| `world.level.levelgen.structure.structures.MineshaftPieces$MineShaftCorridor.hasSturdyNeighbours` | `Direction` | A–H | 1 |
| `world.level.material.LavaFluid.hasFlammableNeighbours` | `Direction` | A–H | 1 |
| `world.level.pathfinder.AmphibiousNodeEvaluator.getPathType` | `Direction` | A–H | 1 |
| `world.level.saveddata.maps.MapItemSavedData.hasMapInvisibilityItemEquipped` | `EquipmentSlot` | A–H | 1 |

## Horizontal neighbors · plane

Traversal keeps the original order of the four horizontal directions and reduces iterator allocation.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ai.behavior.TryFindLandNearLiquid.lambda$create$4` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.entity.ai.behavior.TryFindLandNearWater.lambda$create$0` | `Direction$Plane.HORIZONTAL` | A | 1 |
| `world.entity.ai.behavior.TryFindLandNearWater.lambda$create$2` | `Direction$Plane.HORIZONTAL` | B–D | 1 |
| `world.entity.ai.behavior.TryLaySpawnOnFluidNearLand.lambda$create$2` | `Direction$Plane.HORIZONTAL` | B–H | 1 |
| `world.entity.ai.behavior.TryLaySpawnOnWaterNearLand.lambda$create$0` | `Direction$Plane.HORIZONTAL` | A | 1 |
| `world.entity.projectile.throwableitemprojectile.AbstractThrownPotion.extinguishFires` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.entity.projectile.throwableitemprojectile.AbstractThrownPotion.onHitBlock` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.Level.updateNeighbourForOutputSignal` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.ChorusFlowerBlock.allNeighborsEmpty` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.ChorusFlowerBlock.canSurvive` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.ChorusPlantBlock.canSurvive` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.MossyCarpetBlock.createTopperWithSideChance` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.MossyCarpetBlock.getUpdatedState` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.RailState.countPotentialConnections` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.RedStoneWireBlock.animateTick` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.getMissingConnections` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.updateIndirectNeighbourShapes` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedStoneWireBlock.updatesOnShapeChange` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.block.RedstoneWireBlock.animateTick` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.getMissingConnections` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.updateIndirectNeighbourShapes` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.RedstoneWireBlock.updatesOnShapeChange` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.block.ScaffoldingBlock.getDistance` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.SugarCaneBlock.canSurvive` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.VineBlock.copyRandomFaces` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.VineBlock.getUpdatedState` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.block.sounds.AmbientDesertBlockSoundsPlayer.shouldPlayAmbientSandSound` | `Direction$Plane.HORIZONTAL` | A–E | 1 |
| `world.level.block.sounds.AmbientLeavesBlockSoundPlayer.playAmbientLeavesSounds` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.levelgen.feature.BonusChestFeature.place` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.CoralFeature.placeCoralBlock` | `Direction$Plane.HORIZONTAL` | A–D | 1 |
| `world.level.levelgen.feature.CrevasseFeature.hasSteepNeighbor` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.CrevasseFeature.removeDisconnectedColumns` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.CrevasseFeature.sealExternalSides` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.CrevasseFeature.wouldExposeSideLiquid` | `Direction$Plane.HORIZONTAL` | F–H | 1 |
| `world.level.levelgen.feature.DripstoneClusterFeature.canPlacePool` | `Direction$Plane.HORIZONTAL` | A–C | 1 |
| `world.level.levelgen.feature.MonsterRoomFeature.place` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.PointedDripstoneFeature.createPatchOfDripstoneBlocks` | `Direction$Plane.HORIZONTAL` | A–C | 1 |
| `world.level.levelgen.feature.SpeleothemClusterFeature.canPlacePool` | `Direction$Plane.HORIZONTAL` | D–H | 1 |
| `world.level.levelgen.feature.SpeleothemFeature.createPatchOfBaseBlocks` | `Direction$Plane.HORIZONTAL` | D–H | 1 |
| `world.level.levelgen.feature.UnderwaterMagmaFeature.isValidPlacement` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.foliageplacers.FoliagePlacer.placeLeavesRowWithHangingLeavesBelow` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.levelgen.feature.treedecorators.CocoaDecorator.lambda$place$1` | `Direction$Plane.HORIZONTAL` | B–H | 1 |
| `world.level.levelgen.feature.treedecorators.CocoaDecorator.lambda$place$2` | `Direction$Plane.HORIZONTAL` | A | 1 |
| `world.level.levelgen.feature.treedecorators.ShelfMushroomDecorator.hasHorizontallyAdjacentShelfMushroom` | `Direction$Plane.HORIZONTAL` | E–H | 1 |
| `world.level.levelgen.structure.structures.WoodlandMansionPieces$MansionGrid.get1x2RoomDirection` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.material.FlowingFluid.getSlopeDistance` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.material.FlowingFluid.getSpread` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.material.FlowingFluid.sourceNeighborCount` | `Direction$Plane.HORIZONTAL` | A–H | 1 |
| `world.level.redstone.RedstoneWireEvaluator.getIncomingWireSignal` | `Direction$Plane.HORIZONTAL` | A–H | 1 |

## Empty-handler branches · event

Of 28 sites in each build, 23 check `EntityInsideBlockEvent`. Registered handlers keep the event path active.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ExperienceOrb.merge` | `ExperienceOrbMergeEvent` | A–H | 1 |
| `world.entity.ai.navigation.PathNavigation.createPath` | `EntityPathfindEvent` | A–H | 1 |
| `world.entity.animal.panda.Panda.sit` | `EntityToggleSitEvent` | A–H | 1 |
| `world.entity.animal.sheep.Sheep.ate` | `SheepRegrowWoolEvent` | A–H | 1 |
| `world.level.NaturalSpawner.isValidSpawnPostitionForType` | `PreCreatureSpawnEvent` | A–H | 1 |
| `world.level.block.BaseFireBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.BasePressurePlateBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.BigDripleafBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.BubbleColumnBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.ButtonBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.CactusBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.CampfireBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.CropBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.DetectorRailBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.EndGatewayBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.EndPortalBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.EyeblossomBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.FrogspawnBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.HoneyBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.HopperBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.LavaCauldronBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.LayeredCauldronBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.LilyPadBlock.entityInside` | `EntityInsideBlockEvent` | B–H | 1 |
| `world.level.block.NetherPortalBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.PitcherCropBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.SweetBerryBushBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.WaterlilyBlock.entityInside` | `EntityInsideBlockEvent` | A | 1 |
| `world.level.block.WebBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |
| `world.level.block.WitherRoseBlock.entityInside` | `EntityInsideBlockEvent` | A–H | 1 |

## Object hash codes · scalar

Hashing by field avoids a varargs array. See [allocation measurements](performance.md).

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `network.chat.Style.hashCode` | `Objects.hash` | A–H | 1 |
| `network.chat.TextColor.hashCode` | `Objects.hash` | A–H | 1 |
| `server.level.TicketType.hashCode` | `Objects.hash` | A–H | 1 |
| `world.level.chunk.status.ChunkStep.hashCode` | `Objects.hash` | A–H | 1 |
| `world.level.levelgen.structure.BoundingBox.hashCode` | `Objects.hash` | A–H | 1 |
| `world.phys.Vec2.hashCode` | `Objects.hash` | D–H | 1 |

## Short-circuit queries · stream

Selected stream queries become loops with early exits. See [Core internals](core.md) for the scope of general transformations.

| Class and method | Target | Builds | Sites per build |
|---|---|---|---|
| `server.players.SleepStatus.areEnoughDeepSleeping` | `Stream.anyMatch` | A–H | 1 |
| `world.entity.ai.sensing.GolemSensor.checkForNearbyGolem` | `Stream.anyMatch` | A–H | 1 |
| `world.item.enchantment.Enchantment.matchingSlot` | `Stream.anyMatch` | A–H | 1 |

The source archive includes per-build records with full package names under `evidence/core`. Match the build number above to select the correct file.

## 7.0 · mob

[Details and tests](mob7.md)

| Class and method | Mechanism | Builds | Sites per build |
|---|---|---|---|
| `world.entity.ai.sensing.Sensing.<init>` | `M01.sightCapacity` | A–H | 1 |
| `world.entity.ai.sensing.NearestLivingEntitySensor.doTick` | `M02.stableRanking` | A–H | 1 |
| `world.entity.ai.attributes.AttributeInstance.calculateValue` | `M03.unmodified` | A–H | 1 |
| `world.level.pathfinder.PathFinder.findPath` | `M04.pathOrdering` | A–H | 1 |
| `world.level.pathfinder.BinaryHeap.clear` | `M05.releaseHeap` | A–H | 1 |
| `world.level.pathfinder.WalkNodeEvaluator.checkNeighbourBlocks` | `M06.hazardTable` | A–H | 1 |
| `world.level.pathfinder.WalkNodeEvaluator.hasCollisions` | `M07.collisionFunction` | A–H | 1 |
| `world.phys.shapes.BitSetDiscreteVoxelShape.withFilledBounds` | `M08.voxelRanges` | A–H | 1 |
| `world.phys.shapes.DiscreteVoxelShape.firstFull` | `M09.columnBits` | A–H | 1 |
| `world.phys.shapes.DiscreteVoxelShape.lastFull` | `M09.columnBits` | A–H | 1 |
| `world.phys.Vec3.projectedOn` | `M10.scalarProjection` | A–H | 1 |
| `world.level.block.entity.HopperBlockEntity.isFullContainer` | `M11.linearSlots` | A–H | 1 |
| `world.level.block.entity.HopperBlockEntity.entityInside` | `M12.intakeOverlap` | A–H | 1 |
| `world.entity.item.ItemEntity.areMergable` | `M13.itemPrefilter` | A–H | 1 |

## 7.0 · world

[Details and tests](world7.md)

| Class and method | Mechanism | Builds | Sites per build |
|---|---|---|---|
| `world.level.biome.BiomeManager.getBiome` | `W01.cornerPrefix` | A–H | 1 |
| `world.level.biome.Climate$RTree$Node.distance` | `W02.sevenAxes` | A–H | 1 |
| `world.level.lighting.ChunkSkyLightSources.fill` | `W03.replicatedLightFill` | A–H | 1 |
| `world.level.lighting.ChunkSkyLightSources.getHighestLowestSourceY` | `W04.packedLightMaximum` | A–H | 1 |
| `world.level.chunk.LevelChunkSection.setBlockState` | `W05.identicalSectionWrite` | A–H | 1 |
| `world.level.chunk.PalettedContainer.count` | `W06.paletteHistogram` | A–H | 1 |
| `world.level.material.FlowingFluid$SpreadContext.isHole` | `W07.fluidHoleBits` | A–H | 1 |
| `world.level.block.state.StateHolder.cycle` | `W08.propertySuccessor` | A–H | 1 |
| `world.level.levelgen.structure.pieces.PiecesContainer.isInsidePiece` | `W09.pieceMembership` | A–H | 1 |
| `world.level.levelgen.structure.pieces.PiecesContainer.calculateBoundingBox` | `W10.pieceEnvelope` | A–H | 1 |
| `world.level.levelgen.structure.templatesystem.StructureTemplate$Palette.blocks` | `W11.templateHit` | A–H | 1 |
| `world.level.levelgen.Heightmap.primeHeightmaps` | `W12.heightmapMask` | E–H | 1 |

## 7.0 · network

[Details and tests](network7.md)

| Class and method | Mechanism | Builds | Sites per build |
|---|---|---|---|
| `server.level.ChunkTrackingView.difference` | `N01.columns` | A–H | 1 |
| `server.level.ChunkTrackingView.containsChunkAround` | `N02.nearest` | F–H | 1 |
| `network.Utf8String.write` | `N03.ascii` | A–H | 1 |
| `network.FriendlyByteBuf.writeEnumSet` | `N04.enumMask` | A–H | 1 |
| `nbt.CompoundTag.sizeInBytes` | `N05.entryCursor` | A–H | 1 |
| `nbt.CompoundTag.write` | `N05.entryCursor` | A–H | 1 |
| `nbt.ListTag.copy` | `N06.bulkScalarCopy` | A–H | 1 |
| `nbt.CompoundTag.getCompoundOrEmpty` | `N07.typedLookup` | A–H | 1 |
| `nbt.CompoundTag.getListOrEmpty` | `N07.typedLookup` | A–H | 1 |
| `nbt.StringTagVisitor.handleKeyEscape` | `N08.keyGrammar` | A–H | 1 |
| `nbt.StringTag.quoteAndEscape` | `N09.directQuote` | A–H | 1 |
| `nbt.StringTagVisitor.visitString` | `N09.directQuote` | A–H | 1 |
| `nbt.NbtOps.createByteList` | `N10.absoluteRead` | A–H | 1 |
| `resources.Identifier.toString` | `N11.identifierText` | A–H | 1 |
| `resources.Identifier.toLanguageKey` | `N12.fusedKey` | A–H | 2 |
| `nbt.ListTag.write` | `N13.inlineWrapper` | A–H | 1 |
| `nbt.ByteArrayTag.remove` | `N14.primitiveSlices` | A–H | 1 |
| `nbt.IntArrayTag.remove` | `N14.primitiveSlices` | A–H | 1 |
| `nbt.LongArrayTag.remove` | `N14.primitiveSlices` | A–H | 1 |

## 7.0 · foundation

[Details and tests](foundation7.md)

| Class and method | Mechanism | Builds | Sites per build |
|---|---|---|---|
| `core.Cursor3D.advance` | `F01-carry` | A–H | 1 |
| `core.SectionPos.blockToSection` | `F02-packedSection` | A–H | 1 |
| `util.Mth.wrapDegrees` | `F03-degreeRange` | A–H | 2 |
| `util.Mth.ceillog2` | `F04-bitLength` | A–H | 1 |
| `util.Mth.log2` | `F04-bitLength` | A–H | 1 |
| `util.Mth.smallestEncompassingPowerOfTwo` | `F04-bitLength` | A–H | 1 |
| `util.ARGB.average` | `F05-colorAverage` | A–H | 1 |
| `util.StringUtil.stripColor` | `F06-formatMarker` | A–H | 1 |
| `util.StringUtil.endsWithNewLine` | `F07-lines` | A–H | 1 |
| `util.StringUtil.lineCount` | `F07-lines` | A–H | 1 |
| `util.StringUtil.filterText` | `F08-cleanRuns` | A–H | 1 |
| `core.NonNullList.clear` | `F09-linearClear` | A–H | 1 |
| `util.ArrayListDeque.copyCount` | `F10-ringSegments` | A–H | 1 |
| `util.ArrayListDeque.getIndex` | `F10-ringSegments` | A–H | 1 |
| `world.ticks.LevelChunkTicks.hasScheduledTick` | `F11-emptyTickIndex` | A–H | 1 |
| `world.ticks.LevelChunkTicks.pack` | `F12-tinyTickSave` | A–H | 1 |
| `world.level.saveddata.maps.MapItemSavedData$HoldingPlayer.createPatch` | `F13-pixelRows` | A–H | 1 |
| `util.random.WeightedList$Compact.get` | `F14-prefixWeights` | A–H | 1 |
| `util.ClassInstanceMultiMap.add` | `F15-baseBucket` | A–H | 1 |
| `util.ClassInstanceMultiMap.remove` | `F15-baseBucket` | A–H | 1 |
