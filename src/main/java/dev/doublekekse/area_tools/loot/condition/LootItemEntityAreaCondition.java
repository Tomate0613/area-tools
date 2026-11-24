package dev.doublekekse.area_tools.loot.condition;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.doublekekse.area_lib.AreaLib;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public record LootItemEntityAreaCondition(
    Identifier areaId,
    LootContext.EntityTarget entityTarget
) implements LootItemCondition {
    public static MapCodec<LootItemEntityAreaCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Identifier.CODEC.fieldOf("area_id").forGetter(LootItemEntityAreaCondition::areaId),
        LootContext.EntityTarget.CODEC.fieldOf("entity").forGetter(LootItemEntityAreaCondition::entityTarget)
    ).apply(instance, LootItemEntityAreaCondition::new));

    @Override
    public boolean test(LootContext lootContext) {
        var area = AreaLib.getServerArea(lootContext.getLevel().getServer(), areaId);
        var entity = lootContext.getOptional(this.entityTarget.contextParam());
        return area != null && entity != null && area.contains(entity);
    }

    @Override
    public @NonNull MapCodec<? extends LootItemCondition> codec() {
        return CODEC;
    }

    @Override
    public @Nullable Boolean constantValue(ConstantConditionEvaluationContext context) {
        // TODO
        // return !context.contextKeySet().allowed().contains(entityTarget.contextParam()) ? true : null;
        return null;
    }

    @Override
    public void validate(ValidationContext context) {
    }
}
