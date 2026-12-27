package com.magistuarmory.client.chain;

import com.magistuarmory.config.GeneralConfig;
import com.magistuarmory.config.ModConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import me.shedaniel.autoconfig.AutoConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class FlailModel implements BakedModel {
    // Values never retain the entity. Each hand and perspective has its own simulation.
    private static final Map<LivingEntity, EnumMap<ItemDisplayContext, Motion>> STATES = new WeakHashMap<>();

    private static final class Motion {
        final Pendulum pendulum = new Pendulum();
        final FlailModelType type;
        final GeneralConfig.ChainPhysics mode;
        Chain chain;

        Motion(FlailModelType type, GeneralConfig.ChainPhysics mode) {
            this.type = type;
            this.mode = mode;
        }
    }

    private final LivingEntity owner;
    private final FlailModelType type;
    private final BakedModel held;
    private GeneralConfig.ChainPhysics mode;

    public FlailModel(BakedModel held, FlailModelType type, LivingEntity owner) {
        this.held = held;
        this.type = type;
        this.owner = owner;
    }

    @Override public boolean useAmbientOcclusion() { return held.useAmbientOcclusion(); }
    @Override public boolean isGui3d() { return held.isGui3d(); }
    @Override public boolean usesBlockLight() { return held.usesBlockLight(); }
    @Override public boolean isCustomRenderer() { return held.isCustomRenderer(); }
    @Override public TextureAtlasSprite getParticleIcon() { return held.getParticleIcon(); }
    @Override public ItemTransforms getTransforms() { return held.getTransforms(); }
    @Override public ItemOverrides getOverrides() { return held.getOverrides(); }

    private final Vector3d[][] nodes = new Vector3d[3][5];
    private final Quaterniond[][] frames = new Quaterniond[3][4];
    private final Vector3d[] rest = new Vector3d[3];
    private final Quaterniond[] turns = {new Quaterniond(), new Quaterniond(), new Quaterniond()};

    public BakedModel animate(ItemDisplayContext context, PoseStack poseStack) {
        if (context != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                && context != ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
            return held;
        }
        mode = AutoConfig.getConfigHolder(ModConfig.class).getConfig().general.chainPhysics;
        if (mode == null) mode = GeneralConfig.ChainPhysics.FULL;
        var states = STATES.computeIfAbsent(owner, key -> new EnumMap<>(ItemDisplayContext.class));
        if (mode == GeneralConfig.ChainPhysics.OFF) {
            states.remove(context);
            return held;
        }
        Minecraft minecraft = Minecraft.getInstance();
        var camera = minecraft.gameRenderer.getMainCamera();
        var eye = camera.getPosition();
        Matrix4d matrix = new Matrix4d().translation(eye.x, eye.y, eye.z)
                .rotateY(Math.toRadians(-180.0 - camera.getYRot()))
                .rotateX(Math.toRadians(-camera.getXRot()))
                .mul(new Matrix4d(poseStack.last().pose()));
        boolean wooden = type == FlailModelType.WOODEN_PENDULUM;
        Vector3d pivot = matrix.transformPosition(wooden
                ? new Vector3d(0, 1.0 / 16, 0)
                : new Vector3d(0, 6.0 / 16, -0.5 / 16));
        Vector3d axis = matrix.transformDirection(wooden
                ? new Vector3d(0, -1, 0)
                : new Vector3d(0, -0.92388, -0.382683));
        double scale = axis.length();
        if (!(scale > 1e-5) || Math.abs(matrix.determinant()) < 1e-10) return held;

        Vector3d side = matrix.transformDirection(new Vector3d(0, 0, -1)).normalize();
        Motion state = states.get(context);
        if (state == null || state.type != type || state.mode != mode) {
            state = new Motion(type, mode);
            states.put(context, state);
        }
        double time = (owner.tickCount + (double) minecraft.getFrameTime()) * .05;
        Matrix4d inverse = new Matrix4d(matrix).invert();

        if (wooden) {
            Vector3d direction = state.pendulum.step(time, pivot, axis.normalize(), side, scale * .51);
            turns[0].rotationTo(new Vector3d(0, 4.84, -9.6).normalize(),
                    inverse.transformDirection(direction).normalize());
        } else if (mode == GeneralConfig.ChainPhysics.RIGID) {
            Vector3d direction = state.pendulum.step(time, pivot, axis.normalize(), side, scale * 10.5 / 16.0);
            turns[0].rotationTo(new Vector3d(0, 0, -1), inverse.transformDirection(direction).normalize());
            for (int i = 1; i < type.chainCount(); i++) turns[i].set(turns[0]);
        } else {
            int chainCount = type.chainCount();
            if (state.chain == null) state.chain = new Chain(chainCount);
            state.chain.step(time, pivot, axis.normalize(), side, scale / 16.0);
            for (int i = 0; i < chainCount; i++) {
                rest[i] = new Vector3d(0, 0, -1).rotateY(i == 0 ? 0 : i == 1 ? Math.PI / 8 : -Math.PI / 8);
                for (int j = 0; j <= 4; j++) {
                    nodes[i][j] = inverse.transformDirection(new Vector3d(state.chain.p[i][j]).sub(pivot));
                    if (j == 0) continue;
                    Vector3d direction = new Vector3d(nodes[i][j]).sub(nodes[i][j - 1]);
                    if (direction.lengthSquared() < 1e-12) direction.set(rest[i]);
                    frames[i][j - 1] = new Quaterniond().rotationTo(rest[i], direction.normalize());
                }
                turns[i] = frames[i][3];
            }
        }
        return this;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState blockState, Direction side, RandomSource random) {
        List<BakedQuad> source = held.getQuads(blockState, side, random);
        if (mode == null || mode == GeneralConfig.ChainPhysics.OFF || source.isEmpty()) return source;
        int chainCount = type.chainCount();
        if (source.size() != (chainCount == 0 ? 42 : 6 + 24 * chainCount)) return source;

        List<BakedQuad> result = new ArrayList<>(source.size());
        Vector3d vector = new Vector3d();
        int index = -1;
        for (BakedQuad quad : source) {
            index++;
            int group = chainCount == 0 ? 0 : (index - 6) / 24;
            Quaterniond turn = turns[group];
            double pivotY = chainCount == 0 ? 9.0 / 16 : 14.0 / 16;
            double pivotZ = chainCount == 0 ? .5 : 7.5 / 16;
            double shift = chainCount == 3 && group == 0 ? 1.0 / 16 : 0;
            int[] vertices = quad.getVertices();
            int stride = vertices.length / 4;
            float minimumZ = 10;
            for (int vertex = 0; vertex < vertices.length; vertex += stride) {
                minimumZ = Math.min(minimumZ, Float.intBitsToFloat(vertices[vertex + 2]));
            }
            if (chainCount == 0 ? minimumZ >= 6.99f / 16 : index < 6) {
                result.add(quad);
                continue;
            }
            if (chainCount != 0 && mode == GeneralConfig.ChainPhysics.FULL) {
                flex(quad, group, shift, result);
                continue;
            }

            vertices = vertices.clone();
            for (int vertex = 0; vertex < vertices.length; vertex += stride) {
                vector.set(Float.intBitsToFloat(vertices[vertex]) - .5,
                                Float.intBitsToFloat(vertices[vertex + 1]) + shift - pivotY,
                                Float.intBitsToFloat(vertices[vertex + 2]) - pivotZ)
                        .rotate(turn).add(.5, pivotY, pivotZ);
                for (int axis = 0; axis < 3; axis++) {
                    vertices[vertex + axis] = Float.floatToIntBits((float) vector.get(axis));
                }
                int normal = vertices[vertex + 7];
                turn.transform(vector.set((byte) normal, (byte) (normal >> 8), (byte) (normal >> 16)));
                vertices[vertex + 7] = normal & 0xff000000;
                for (int axis = 0; axis < 3; axis++) {
                    vertices[vertex + 7] |= ((int) Math.round(Math.max(-127, Math.min(127, vector.get(axis)))) & 255) << (8 * axis);
                }
            }
            Direction face = quad.getDirection();
            turn.transform(vector.set(face.getStepX(), face.getStepY(), face.getStepZ()));
            result.add(new BakedQuad(vertices, quad.getTintIndex(),
                    Direction.getNearest((float) vector.x, (float) vector.y, (float) vector.z),
                    quad.getSprite(), quad.isShade()));
        }
        return result;
    }

    private static double coordinate(int[] vertices, int index) {
        return Float.intBitsToFloat(vertices[index]);
    }

    private static Vector3d xyz(int[] vertices, int vertex) {
        return new Vector3d(coordinate(vertices, vertex) - .5,
                coordinate(vertices, vertex + 1) - .875,
                coordinate(vertices, vertex + 2) - .46875);
    }

    private void flex(BakedQuad quad, int group, double lift, List<BakedQuad> result) {
        int[] input = quad.getVertices();
        int stride = input.length / 4;
        double[] along = new double[4];
        double minimum = 99;
        double maximum = -99;
        for (int vertex = 0; vertex < 4; vertex++) {
            along[vertex] = xyz(input, vertex * stride).dot(rest[group]) * 16;
            minimum = Math.min(minimum, along[vertex]);
            maximum = Math.max(maximum, along[vertex]);
        }
        boolean longFace = maximum - minimum > 11;
        int firstPart = longFace || maximum < .1 ? 0 : 3;
        for (int part = firstPart; part <= (longFace ? 3 : firstPart); part++) {
            int[] output = input.clone();
            Quaterniond rotation = frames[group][part];
            for (int vertex = 0; vertex < 4; vertex++) {
                int offset = vertex * stride;
                double position = along[vertex];
                Vector3d point = xyz(input, offset);
                point.y += lift;
                if (longFace) {
                    int next = (vertex + 1) % 4;
                    if (Math.abs(along[next] - along[vertex]) < 6) next = (vertex + 3) % 4;
                    double cut = along[vertex] < 6 ? part * 2 : part == 3 ? 13 : part * 2 + 2;
                    double amount = (cut - position) / (along[next] - position);
                    point.lerp(xyz(input, next * stride).add(0, lift, 0), amount);
                    for (int uv = 4; uv <= 5; uv++) {
                        double value = coordinate(input, offset + uv);
                        output[offset + uv] = Float.floatToIntBits((float) (value
                                + amount * (coordinate(input, next * stride + uv) - value)));
                    }
                    position = cut;
                }
                int joint = part;
                if (longFace && part < 3 && position == part * 2 + 2) joint++;
                point.fma(-joint * 2.0 / 16, rest[group]);
                frames[group][joint].transform(point).add(nodes[group][joint]).add(.5, .875, .46875);
                for (int axis = 0; axis < 3; axis++) {
                    output[offset + axis] = Float.floatToIntBits((float) point.get(axis));
                }
                int normal = input[offset + 7];
                rotation.transform(point.set((byte) normal, (byte) (normal >> 8), (byte) (normal >> 16)));
                output[offset + 7] = normal & 0xff000000;
                for (int axis = 0; axis < 3; axis++) {
                    output[offset + 7] |= ((int) Math.round(Math.max(-127, Math.min(127, point.get(axis)))) & 255) << (8 * axis);
                }
            }
            Direction face = quad.getDirection();
            Vector3d faceVector = rotation.transform(new Vector3d(face.getStepX(), face.getStepY(), face.getStepZ()));
            result.add(new BakedQuad(output, quad.getTintIndex(),
                    Direction.getNearest((float) faceVector.x, (float) faceVector.y, (float) faceVector.z),
                    quad.getSprite(), quad.isShade()));
        }
    }
}
