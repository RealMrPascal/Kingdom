package com.cobblemon.mod.common.block.typeplate

import com.cobblemon.mod.common.CobblemonBlocks
import com.cobblemon.mod.common.api.types.ElementalType
import com.cobblemon.mod.common.api.types.ElementalTypes
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.DirectionalBlock
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.SimpleWaterloggedBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes
import net.minecraft.world.phys.shapes.VoxelShape

/**
 * A type plate block (wow)
 * Logic should be diverted to a [TypePlateMechanic] class whenever possible.
 *
 * @author whatsy
 * @since December 2nd, 2026
 */
class TypePlateBlock(properties: Properties, val type: ElementalType) : DirectionalBlock(properties), SimpleWaterloggedBlock {

    companion object {
        val CODEC: MapCodec<TypePlateBlock> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                propertiesCodec(),
                ElementalType.BY_STRING_CODEC.fieldOf("type").forGetter(TypePlateBlock::type)
            ).apply(instance, ::TypePlateBlock)
        }

        val ACTIVATED = BooleanProperty.create("activated")
        val ROTATION = IntegerProperty.create("rotation", 0, 3)
        val FACING = DirectionalBlock.FACING

        private val SHAPES = mapOf(
            Direction.UP to Shapes.box(3.0 / 16.0, 0.0, 2.0 / 16.0, 13.0 / 16.0, 3.0 / 16.0, 14.0 / 16.0),
            Direction.DOWN to Shapes.box(3.0 / 16.0, 13.0 / 16.0, 2.0 / 16.0, 13.0 / 16.0, 1.0, 14.0 / 16.0),
            Direction.NORTH to Shapes.box(3.0 / 16.0, 2.0 / 16.0, 13.0 / 16.0, 13.0 / 16.0, 14.0 / 16.0, 1.0),
            Direction.SOUTH to Shapes.box(3.0 / 16.0, 2.0 / 16.0, 0.0, 13.0 / 16.0, 14.0 / 16.0, 3.0 / 16.0),
            Direction.EAST to Shapes.box(0.0, 2.0 / 16.0, 3.0 / 16.0, 3.0 / 16.0, 14.0 / 16.0, 13.0 / 16.0),
            Direction.WEST to Shapes.box(13.0 / 16.0, 2.0 / 16.0, 3.0 / 16.0, 1.0, 14.0 / 16.0, 13.0 / 16.0)
        )

        private val typeToBlockMap: Map<Block, ElementalType> by lazy {
            mapOf(
                CobblemonBlocks.BLANK_PLATE to ElementalTypes.NORMAL,
                CobblemonBlocks.FLAME_PLATE to ElementalTypes.FIRE,
                CobblemonBlocks.SPLASH_PLATE to ElementalTypes.WATER,
                CobblemonBlocks.ZAP_PLATE to ElementalTypes.ELECTRIC,
                CobblemonBlocks.MEADOW_PLATE to ElementalTypes.GRASS,
                CobblemonBlocks.ICICLE_PLATE to ElementalTypes.ICE,
                CobblemonBlocks.FIST_PLATE to ElementalTypes.FIGHTING,
                CobblemonBlocks.TOXIC_PLATE to ElementalTypes.POISON,
                CobblemonBlocks.EARTH_PLATE to ElementalTypes.GROUND,
                CobblemonBlocks.SKY_PLATE to ElementalTypes.FLYING,
                CobblemonBlocks.MIND_PLATE to ElementalTypes.PSYCHIC,
                CobblemonBlocks.INSECT_PLATE to ElementalTypes.BUG,
                CobblemonBlocks.STONE_PLATE to ElementalTypes.ROCK,
                CobblemonBlocks.SPOOKY_PLATE to ElementalTypes.GHOST,
                CobblemonBlocks.DRACO_PLATE to ElementalTypes.DRAGON,
                CobblemonBlocks.DREAD_PLATE to ElementalTypes.DARK,
                CobblemonBlocks.IRON_PLATE to ElementalTypes.STEEL,
                CobblemonBlocks.PIXIE_PLATE to ElementalTypes.FAIRY
            )
        }

        private val typeToMechanicMap: Map<ElementalType, TypePlateMechanic> by lazy {
            mapOf(
                ElementalTypes.WATER to WaterPlateMechanic()
            )
        }

        /**
         * Get the [TypePlateMechanic] for the given [ElementalType]
         *
         * @param type The [ElementalType] to check.
         * @return The [TypePlateMechanic], if existing.
         */
        fun getPlateMechanic(type: ElementalType): TypePlateMechanic? {
            return typeToMechanicMap[type]
        }

        fun getPlateType(block: Block): ElementalType? {
            return typeToBlockMap[block]
        }

        fun getTypePlate(type: ElementalType): Block? {
            return typeToBlockMap.entries.firstOrNull { it.value == type }?.key
        }
    }

    init {
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.UP)
            .setValue(ROTATION, 0)
            .setValue(ACTIVATED, false)
            .setValue(WATERLOGGED, false)
        )
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState {
        val rotation = when (context.horizontalDirection.opposite) {
            Direction.EAST -> 1
            Direction.SOUTH -> 2
            Direction.WEST -> 3
            else -> 0
        }
        return defaultBlockState()
            .setValue(FACING, context.clickedFace)
            .setValue(ROTATION, rotation)
            .setValue(BlockStateProperties.WATERLOGGED, context.level.isWaterAt(context.clickedPos))
    }

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, movedByPiston: Boolean) {
        getPlateMechanic(type)?.onPlace(state, level, pos, oldState, movedByPiston, this)
        super.onPlace(state, level, pos, oldState, movedByPiston)
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        getPlateMechanic(type)?.tick(state, level, pos, random, this)
        super.tick(state, level, pos, random)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape {
        val facing = state.getValue(FACING)
        if (facing.axis == Direction.Axis.Y && state.getValue(ROTATION) % 2 == 1) {
            return if (facing == Direction.UP) {
                Shapes.box(2.0 / 16.0, 0.0, 3.0 / 16.0, 14.0 / 16.0, 3.0 / 16.0, 13.0 / 16.0)
            } else {
                Shapes.box(2.0 / 16.0, 13.0 / 16.0, 3.0 / 16.0, 14.0 / 16.0, 1.0, 13.0 / 16.0)
            }
        }
        return SHAPES.getValue(facing)
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block?, BlockState?>) {
        builder.add(FACING, ROTATION, ACTIVATED, BlockStateProperties.WATERLOGGED)
    }

    override fun getFluidState(state: BlockState): FluidState {
        return if (state.getValue(BlockStateProperties.WATERLOGGED)) Fluids.WATER.getSource(false) else super.getFluidState(state)
    }

    override fun getLightBlock(state: BlockState, level: BlockGetter, pos: BlockPos): Int {
        return 0
    }

    override fun onRemove(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        newState: BlockState,
        movedByPiston: Boolean
    ) {
        getPlateMechanic(type)?.onRemove(state, level, pos, newState, movedByPiston, this)
        super.onRemove(state, level, pos, newState, movedByPiston)
    }

    override fun codec(): MapCodec<out TypePlateBlock> = CODEC

    override fun updateShape(
        state: BlockState,
        direction: Direction,
        neighborState: BlockState,
        level: LevelAccessor,
        pos: BlockPos,
        neighborPos: BlockPos
    ): BlockState? {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level))
        }
        return if (!state.canSurvive(level, pos)) {
            Blocks.AIR.defaultBlockState()
        } else super.updateShape(state, direction, neighborState, level, pos, neighborPos)
    }

    override fun getRenderShape(state: BlockState) = RenderShape.MODEL

    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos): Boolean {
        getPlateMechanic(type)?.canSurvive(state, level, pos, this)?.let { return it }
        return level.getBlockState(pos.relative(state.getValue(FACING).opposite)).isSolid
    }
}