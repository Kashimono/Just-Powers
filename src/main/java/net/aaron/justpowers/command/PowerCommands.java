package net.aaron.justpowers.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.stream.Collectors;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.data.PowerData;
import net.aaron.justpowers.network.PowerNetwork;
import net.aaron.justpowers.power.Power;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JustPowers.ID)
public final class PowerCommands {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var root = Commands.literal(JustPowers.ID);
        root.then(Commands.literal("list").executes(ctx -> {
            String ids = JustPowers.POWERS.all().stream().map(p -> p.id().toString()).collect(Collectors.joining(", "));
            ctx.getSource().sendSuccess(() -> Component.translatable("commands.justpowers.list", ids), false);
            return 1;
        }));
        for (String operation : new String[]{"give", "remove", "energy", "resetcooldowns", "info"}) {
            var target = Commands.argument("player", EntityArgument.player());
            com.mojang.brigadier.Command<CommandSourceStack> run = ctx -> execute(ctx, operation);
            switch (operation) {
                case "give" -> target.then(Commands.argument("power", ResourceLocationArgument.id())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(
                                JustPowers.POWERS.all().stream().map(Power::id), builder)).executes(run));
                case "energy" -> target.then(Commands.argument("amount", IntegerArgumentType.integer(0)).executes(run));
                default -> target.executes(run);
            }
            root.then(Commands.literal(operation).requires(source -> source.hasPermission(2)).then(target));
        }
        event.getDispatcher().register(root);
    }

    private static int execute(CommandContext<CommandSourceStack> ctx, String operation)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        PowerData data = PowerData.of(player);
        CommandSourceStack source = ctx.getSource();
        if (operation.equals("give")) {
            ResourceLocation id = ResourceLocationArgument.getId(ctx, "power");
            Power power = JustPowers.POWERS.find(id).orElse(null);
            if (power == null) {
                source.sendFailure(Component.translatable("commands.justpowers.unknown", id));
                return 0;
            }
            PowerNetwork.equip(player, power);
        } else if (operation.equals("remove")) {
            PowerNetwork.equip(player, null);
        } else if (data.power() == null && !operation.equals("info")) {
            source.sendFailure(Component.translatable("commands.justpowers.empty", player.getDisplayName()));
            return 0;
        } else if (!operation.equals("info")) {
            if (operation.equals("energy")) data.setEnergy(IntegerArgumentType.getInteger(ctx, "amount"));
            else data.resetCooldowns();
            PowerNetwork.sync(player);
        }
        source.sendSuccess(() -> data.power() == null
                ? Component.translatable("commands.justpowers.empty", player.getDisplayName())
                : Component.translatable("commands.justpowers.info", player.getDisplayName(),
                        data.power().displayName(), data.energy(), data.maximum(),
                        data.snapshot(player.serverLevel().getGameTime()).getCompound("cooldowns").size()), false);
        return 1;
    }
}
