package dev.doublekekse.area_tools.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.doublekekse.area_lib.Area;
import dev.doublekekse.area_lib.command.argument.AreaArgument;
import dev.doublekekse.area_tools.component.area.EnvironmentAttributesComponent;
import dev.doublekekse.area_tools.component.area.EventsComponent;
import dev.doublekekse.area_tools.component.area.RespawnOptionsComponent;
import dev.doublekekse.area_tools.registry.AreaComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.NbtTagArgument;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.attribute.EnvironmentAttribute;

import java.util.List;
import java.util.function.Function;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public class AreaToolsCommand {
    public static final String AREA_NAME = "area_tools";

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext commandBuildContext) {
        var base = literal(AREA_NAME).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));

        trackEvent("on_enter", base, (track) -> track.onEnter);
        trackEvent("on_exit", base, (track) -> track.onExit);
        trackEvent("on_death", base, (track) -> track.onDeath);

        dispatcher.register(
            base.then(
                literal("spawnpoint").then(argument("area", IdentifierArgument.id()).suggests(AreaArgument::listSuggestions).then(literal("create").then(argument("position", Vec3Argument.vec3()).executes(ctx -> {
                        var position = Vec3Argument.getVec3(ctx, "position");

                        return spawnpoint(ctx, new RespawnOptionsComponent(position, 0));
                    }).then(argument("yaw", FloatArgumentType.floatArg()).executes(ctx -> {
                        var position = Vec3Argument.getVec3(ctx, "position");
                        var yaw = FloatArgumentType.getFloat(ctx, "yaw");

                        return spawnpoint(ctx, new RespawnOptionsComponent(position, yaw));
                    })))).then(literal("skip_death_screen").then(argument("skip_death_screen", BoolArgumentType.bool()).executes(ctx -> {
                        return spawnpoint(ctx, o -> o.withSkipDeathScreen(BoolArgumentType.getBool(ctx, "skip_death_screen")));
                    }))).then(literal("inventory_behaviour").then(argument("inventory_behaviour", StringArgumentType.string()).suggests(RespawnOptionsComponent.InventoryBehavior::listSuggestions).executes(ctx -> {
                        return spawnpoint(ctx, o -> o.withInventoryBehaviour(RespawnOptionsComponent.InventoryBehavior.get(StringArgumentType.getString(ctx, "inventory_behaviour"))));
                    }))).then(literal("yaw").then(argument("yaw", FloatArgumentType.floatArg()).executes(ctx -> {
                        return spawnpoint(ctx, o -> o.withYaw(FloatArgumentType.getFloat(ctx, "yaw")));
                    }))).then(literal("clear").executes(ctx -> {
                        var server = ctx.getSource().getServer();
                        var area = AreaArgument.getArea(ctx, "area");

                        area.remove(server, AreaComponents.RESPAWN_OPTIONS);

                        ctx.getSource().sendSuccess(() -> Component.translatable("commands.area_tools.area_tools.spawnpoint.clear"), false);

                        return 1;
                    }))
                )).then(literal("environment_attribute").then(argument("area", IdentifierArgument.id()).suggests(AreaArgument::listSuggestions)
                .then(literal("set").then(argument("environment_attribute", ResourceArgument.resource(commandBuildContext, Registries.ENVIRONMENT_ATTRIBUTE)).then(argument("value", NbtTagArgument.nbtTag()).executes(ctx -> {
                    var area = AreaArgument.getArea(ctx, "area");
                    var environmentAttribute = ResourceArgument.getResource(ctx, "environment_attribute", Registries.ENVIRONMENT_ATTRIBUTE);
                    var value = NbtTagArgument.getNbtTag(ctx, "value");

                    var parsed = environmentAttribute.value().valueCodec().parse(NbtOps.INSTANCE, value);

                    if (!environmentAttribute.value().isPositional()) {
                        ctx.getSource().sendFailure(Component.translatable("commands.area_tools.area_tools.environment_attribute.set.error_is_not_positional", environmentAttribute.toString()));
                        return 0;
                    }

                    if (parsed.error().isPresent()) {
                        ctx.getSource().sendFailure(Component.literal(parsed.error().get().message()));
                        return 0;
                    }

                    if (!area.has(AreaComponents.ENVIRONMENT_ATTRIBUTES)) {
                        area.put(null, AreaComponents.ENVIRONMENT_ATTRIBUTES, new EnvironmentAttributesComponent());
                    }

                    //noinspection unchecked
                    area.get(AreaComponents.ENVIRONMENT_ATTRIBUTES).attributes.put((EnvironmentAttribute<Object>) environmentAttribute.value(), parsed.getOrThrow());
                    area.invalidate(ctx.getSource().getServer());

                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.area_tools.area_tools.environment_attribute.set", environmentAttribute.key().identifier().toString(), area.toString(), value.toString()), true);
                    return 1;
                })))).then(literal("reset").then(argument("environment_attribute", ResourceArgument.resource(commandBuildContext, Registries.ENVIRONMENT_ATTRIBUTE)).executes(ctx -> {
                    var area = AreaArgument.getArea(ctx, "area");
                    var environmentAttribute = ResourceArgument.getResource(ctx, "environment_attribute", Registries.ENVIRONMENT_ATTRIBUTE);
                    var c = area.get(AreaComponents.ENVIRONMENT_ATTRIBUTES);

                    if (c == null) {
                        ctx.getSource().sendFailure(Component.translatable("commands.area_tools.area_tools.environment_attribute.error_no_component"));
                        return 0;
                    }

                    c.attributes.remove(environmentAttribute.value());

                    cleanupEnvironmentAttributesComponent(area);
                    area.invalidate(ctx.getSource().getServer());
                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.area_tools.area_tools.environment_attribute.reset", environmentAttribute.key().identifier().toString(), area.toString()), true);
                    return 1;
                }))).then(literal("timeline")
                    .then(literal("set").then(argument("timeline", ResourceArgument.resource(commandBuildContext, Registries.TIMELINE)).executes(ctx -> {
                        var timeline = ResourceArgument.getTimeline(ctx, "timeline");
                        var area = AreaArgument.getArea(ctx, "area");

                        if (!area.has(AreaComponents.ENVIRONMENT_ATTRIBUTES)) {
                            area.put(null, AreaComponents.ENVIRONMENT_ATTRIBUTES, new EnvironmentAttributesComponent());
                        }

                        area.get(AreaComponents.ENVIRONMENT_ATTRIBUTES).setTimeline(timeline);
                        area.invalidate(ctx.getSource().getServer());

                        ctx.getSource().sendSuccess(() -> Component.translatable("commands.area_tools.area_tools.environment_attribute.timeline.set", area.toString(), timeline.key().identifier().toString()), true);
                        return 1;
                    }))).then(literal("reset").executes(ctx -> {
                        var area = AreaArgument.getArea(ctx, "area");
                        var c = area.get(AreaComponents.ENVIRONMENT_ATTRIBUTES);

                        if (c == null) {
                            ctx.getSource().sendFailure(Component.translatable("commands.area_tools.area_tools.environment_attribute.error_no_component"));
                            return 0;
                        }

                        c.resetTimeline();
                        cleanupEnvironmentAttributesComponent(area);

                        area.invalidate(ctx.getSource().getServer());

                        ctx.getSource().sendSuccess(() -> Component.translatable("commands.area_tools.area_tools.environment_attribute.timeline.reset", area.toString()), true);
                        return 1;
                    }))
                )
            )).then(literal("dump").then(argument("area", IdentifierArgument.id()).suggests(AreaArgument::listSuggestions).executes(ctx -> {
                var area = AreaArgument.getArea(ctx, "area");
                var tag = area.save();
                ctx.getSource().sendSuccess(() -> NbtUtils.toPrettyComponent(tag), false);
                return 1;
            })))
        );
    }

    private static void cleanupEnvironmentAttributesComponent(Area area) {
        var c = area.get(AreaComponents.ENVIRONMENT_ATTRIBUTES);

        if (c == null) {
            return;
        }

        if (c.isEmpty()) {
            area.remove(null, AreaComponents.ENVIRONMENT_ATTRIBUTES);
        }
    }

    private static int spawnpoint(CommandContext<CommandSourceStack> ctx, RespawnOptionsComponent component) throws CommandSyntaxException {
        var server = ctx.getSource().getServer();
        var area = AreaArgument.getArea(ctx, "area");

        area.put(server, AreaComponents.RESPAWN_OPTIONS, component);

        ctx.getSource().sendSuccess(() -> Component.translatable("commands.area_tools.area_tools.spawnpoint"), false);

        return 1;
    }

    private static int spawnpoint(CommandContext<CommandSourceStack> ctx, Function<RespawnOptionsComponent, RespawnOptionsComponent> modification) throws CommandSyntaxException {
        var server = ctx.getSource().getServer();
        var area = AreaArgument.getArea(ctx, "area");
        var component = area.get(AreaComponents.RESPAWN_OPTIONS);

        if (component == null) {
            ctx.getSource().sendFailure(Component.translatable("commands.area_tools.area_tools.spawnpoint.error"));
        }

        area.put(server, AreaComponents.RESPAWN_OPTIONS, modification.apply(component));

        ctx.getSource().sendSuccess(() -> Component.translatable("commands.area_tools.area_tools.spawnpoint"), false);

        return 1;
    }

    static void trackEvent(String trackEvent, LiteralArgumentBuilder<CommandSourceStack> base, Function<EventsComponent, List<String>> lookup) {
        base.then(literal(trackEvent).then(literal("add").then(argument("area", IdentifierArgument.id()).suggests(AreaArgument::listSuggestions).then(argument("command", StringArgumentType.greedyString()).executes(ctx -> {
            var server = ctx.getSource().getServer();
            var area = AreaArgument.getArea(ctx, "area");
            var command = StringArgumentType.getString(ctx, "command");
            var component = area.getOrDefault(AreaComponents.EVENTS, new EventsComponent());

            lookup.apply(component).add(command);
            area.put(server, AreaComponents.EVENTS, component);

            ctx.getSource().sendSuccess(() -> Component.translatable("commands.area_tools.area_tools." + trackEvent + ".add", command), false);

            return 1;
        })))).then(literal("remove").then(argument("area", IdentifierArgument.id()).suggests(AreaArgument::listSuggestions).then(argument("command", StringArgumentType.greedyString()).executes(ctx -> {
            var server = ctx.getSource().getServer();
            var area = AreaArgument.getArea(ctx, "area");
            var command = StringArgumentType.getString(ctx, "command");

            var component = area.get(AreaComponents.EVENTS);

            if (component == null) {
                ctx.getSource().sendFailure(Component.translatable("commands.area_tools.area_tools.track_event.no_events"));
                return 0;
            }

            lookup.apply(component).remove(command);
            ctx.getSource().sendSuccess(() -> Component.translatable("commands.area_tools.area_tools." + trackEvent + ".remove", command), false);

            if (component.isEmpty()) {
                area.remove(server, AreaComponents.EVENTS);
            }

            return 1;
        })))).then(literal("list").then(argument("area", IdentifierArgument.id()).suggests(AreaArgument::listSuggestions).executes(ctx -> {
            var area = AreaArgument.getArea(ctx, "area");
            var component = area.get(AreaComponents.EVENTS);


            if (component == null) {
                ctx.getSource().sendFailure(Component.translatable("commands.area_tools.area_tools.track_event.no_events"));
                return 0;
            }

            var commands = lookup.apply(component);

            for (var command : commands) {
                var style = Style.EMPTY.withClickEvent(new ClickEvent.SuggestCommand(String.format("/%s %s remove %s %s", AREA_NAME, trackEvent, area.getId(), command))).withColor(ChatFormatting.AQUA);
                ctx.getSource().sendSuccess(() -> Component.literal(command).append(" ").append(Component.translatable("commands.area_tools.area_tools.track_event.list.remove").withStyle(style)), false);
            }

            return 1;
        }))));
    }
}
