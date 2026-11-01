package dev.doublekekse.area_tools.component.area;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public record RespawnOptionsComponent(
    Vec3 respawnPoint,
    float respawnYaw,
    Optional<Boolean> skipDeathScreen,
    Optional<InventoryBehavior> inventoryBehaviour
) {
    public enum InventoryBehavior implements StringRepresentable {
        KEEP("keep"),
        DROP("drop"),
        DESTROY("destroy");

        public static final Codec<InventoryBehavior> CODEC = StringRepresentable.fromEnum(InventoryBehavior::values);
        private final String name;

        InventoryBehavior(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public static CompletableFuture<Suggestions> listSuggestions(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
            return SharedSuggestionProvider.suggest(Arrays.stream(InventoryBehavior.values()).map(InventoryBehavior::getSerializedName), builder);
        }

        public static InventoryBehavior get(String name) {
            return Arrays.stream(values())
                .filter(behaviour -> behaviour.getSerializedName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
        }
    }

    public static Codec<RespawnOptionsComponent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Vec3.CODEC.fieldOf("respawn_point").forGetter(v -> v.respawnPoint),
        Codec.FLOAT.fieldOf("respawn_yaw").forGetter(v -> v.respawnYaw),
        Codec.BOOL.optionalFieldOf("skip_death_screen").forGetter(v -> v.skipDeathScreen),
        InventoryBehavior.CODEC.optionalFieldOf("inventory_behaviour").forGetter(v -> v.inventoryBehaviour)
    ).apply(instance, RespawnOptionsComponent::new));


    public RespawnOptionsComponent(
        Vec3 respawnPoint,
        float respawnYaw
    ) {
        this(respawnPoint, respawnYaw, Optional.empty(), Optional.empty());
    }

    public RespawnOptionsComponent withRespawnPoint(Vec3 respawnPoint) {
        return new RespawnOptionsComponent(respawnPoint, respawnYaw, skipDeathScreen, inventoryBehaviour);
    }

    public RespawnOptionsComponent withYaw(float yaw) {
        return new RespawnOptionsComponent(respawnPoint, yaw, skipDeathScreen, inventoryBehaviour);
    }

    public RespawnOptionsComponent withSkipDeathScreen(@Nullable Boolean skip) {
        return new RespawnOptionsComponent(respawnPoint, respawnYaw, Optional.ofNullable(skip), inventoryBehaviour);
    }

    public RespawnOptionsComponent withInventoryBehaviour(RespawnOptionsComponent.@Nullable InventoryBehavior inventoryBehavior) {
        return new RespawnOptionsComponent(respawnPoint, respawnYaw, skipDeathScreen, Optional.ofNullable(inventoryBehavior));
    }
}
