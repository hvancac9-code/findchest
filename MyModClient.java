package com.example.mymod;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DoubleBlockProperties;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class MyModClient implements ClientModInitializer {

    private static final int MAX_RESULTS = 20;

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(
                ClientCommandManager.literal("findchest")
                    .executes(ctx -> run(ctx.getSource(), 64))
                    .then(ClientCommandManager.argument("radius", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> run(ctx.getSource(),
                            IntegerArgumentType.getInteger(ctx, "radius"))))
            )
        );
    }

    private static int run(FabricClientCommandSource source, int radius) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld world = mc.world;
        if (world == null || mc.player == null) return 0;

        BlockPos origin = mc.player.getBlockPos();
        List<BlockPos> found = new ArrayList<>();

        int minCx = (origin.getX() - radius) >> 4, maxCx = (origin.getX() + radius) >> 4;
        int minCz = (origin.getZ() - radius) >> 4, maxCz = (origin.getZ() + radius) >> 4;

        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue;

                for (Map.Entry<BlockPos, BlockEntity> e : chunk.getBlockEntities().entrySet()) {
                    BlockEntity be = e.getValue();
                    boolean isStorage = be instanceof ChestBlockEntity
                        || be instanceof BarrelBlockEntity
                        || be instanceof ShulkerBoxBlockEntity;
                    if (!isStorage) continue;

                    BlockPos pos = e.getKey();
                    if (pos.getSquaredDistance(origin) > (double) radius * radius) continue;

                    BlockState state = be.getCachedState();
                    if (state.getBlock() instanceof ChestBlock
                        && ChestBlock.getDoubleBlockType(state) == DoubleBlockProperties.Type.SECOND) {
                        continue;
                    }
                    found.add(pos.toImmutable());
                }
            }
        }

        found.sort(Comparator.comparingDouble(p -> p.getSquaredDistance(origin)));

        if (found.isEmpty()) {
            source.sendFeedback(Text.literal("Không thấy rương nào trong bán kính " + radius + " block."));
            return 0;
        }

        source.sendFeedback(Text.literal("Tìm thấy " + found.size() + " container (gần nhất trước):"));
        for (int i = 0; i < Math.min(found.size(), MAX_RESULTS); i++) {
            BlockPos p = found.get(i);
            int dist = (int) Math.sqrt(p.getSquaredDistance(origin));
            String name = world.getBlockState(p).getBlock().getName().getString();
            source.sendFeedback(Text.literal(
                (i + 1) + ". " + name + " tại " + p.getX() + " " + p.getY() + " " + p.getZ()
                + " (" + dist + " block)"));
        }
        if (found.size() > MAX_RESULTS) {
            source.sendFeedback(Text.literal("... và " + (found.size() - MAX_RESULTS) + " cái nữa."));
        }
        return found.size();
    }
}
