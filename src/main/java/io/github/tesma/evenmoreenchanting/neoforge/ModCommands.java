package io.github.tesma.evenmoreenchanting.neoforge;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import io.github.tesma.evenmoreenchanting.core.ledger.EnchantmentLedger;
import io.github.tesma.evenmoreenchanting.core.table.TableCapabilities;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeResult;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeResult.Allowed;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeResult.Reason;
import io.github.tesma.evenmoreenchanting.core.upgrade.UpgradeResult.Refused;
import io.github.tesma.evenmoreenchanting.core.xp.PlayerExperience;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Operator commands for trying upgrades without a table: {@code /evenmoreenchanting list} and {@code upgrade}. */
final class ModCommands {
    private static final String KEY = "commands." + EvenMoreEnchanting.MOD_ID + ".";
    private static final SimpleCommandExceptionType NO_ITEM = new SimpleCommandExceptionType(Component.translatable(KEY + "no_item"));
    private static final DynamicCommandExceptionType REFUSED = new DynamicCommandExceptionType(message -> (Component) message);

    private ModCommands() {}

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(EvenMoreEnchanting.MOD_ID)
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("list").executes(context -> list(context.getSource())))
                .then(Commands.literal("upgrade")
                        .then(Commands.argument("enchantment", ResourceArgument.resource(Registries.ENCHANTMENT))
                                .executes(context -> upgrade(context.getSource(),
                                        ResourceArgument.getEnchantment(context, "enchantment"))))));
    }

    private static int upgrade(CommandSourceStack source, Holder<Enchantment> enchantment) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        return switch (EnchantmentUpgrader.upgrade(player, heldItem(player), enchantment, TableCapabilities.UNRESTRICTED)) {
            case Refused refused -> throw REFUSED.create(refused.message());
            case Allowed allowed -> {
                source.sendSuccess(() -> Component.translatable(KEY + "upgrade.success",
                        Enchantment.getFullname(enchantment, allowed.newLevel()), allowed.cost()), true);
                yield allowed.newLevel();
            }
        };
    }

    /** Shows the next level of every enchantment that fits the held item, cheapest tier first. */
    private static int list(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ItemStack item = heldItem(player);
        List<Component> lines = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                .sorted(Comparator.<Holder.Reference<Enchantment>>comparingInt(enchantment -> ProgressionData.of(enchantment).tier())
                        .thenComparing(enchantment -> enchantment.key().identifier()))
                .map(enchantment -> describe(enchantment, EnchantmentUpgrader.check(player, item, enchantment, TableCapabilities.UNRESTRICTED)))
                .filter(line -> line != null)
                .toList();

        if (lines.isEmpty()) {
            source.sendSuccess(() -> Component.translatable(KEY + "list.none"), false);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable(KEY + "list.header", PlayerExperience.points(player), item.getHoverName()), false);
        lines.forEach(line -> source.sendSuccess(() -> line, false));

        EnchantmentLedger ledger = item.getOrDefault(ModDataComponents.LEDGER.get(), EnchantmentLedger.EMPTY);
        long paid = ledger.payments().keySet().stream().mapToLong(ledger::totalPaid).sum();
        source.sendSuccess(() -> Component.translatable(KEY + "list.paid", paid), false);
        return lines.size();
    }

    /** One line of the list, or null for enchantments that have nothing to do with the item. */
    private static Component describe(Holder<Enchantment> enchantment, UpgradeResult result) {
        return switch (result) {
            case Refused refused when refused.reason() == Reason.DISABLED || refused.reason() == Reason.NOT_APPLICABLE -> null;
            case Refused refused -> refused.message().copy().withStyle(ChatFormatting.DARK_GRAY);
            case Allowed allowed -> Component.translatable(KEY + "list.available",
                            Enchantment.getFullname(enchantment, allowed.newLevel()), allowed.cost(), ProgressionData.of(enchantment).tier())
                    .withStyle(ChatFormatting.GREEN);
        };
    }

    private static ItemStack heldItem(ServerPlayer player) throws CommandSyntaxException {
        ItemStack item = player.getMainHandItem();
        if (item.isEmpty()) {
            throw NO_ITEM.create();
        }
        return item;
    }
}
