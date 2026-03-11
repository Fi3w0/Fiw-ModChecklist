package dev.fiw.modsapi.command;

import com.mojang.brigadier.context.CommandContext;
import dev.fiw.modsapi.FiwModsApi;
import dev.fiw.modsapi.verification.WhitelistConfig;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

public final class FiwModsCommand {

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(
                        CommandManager.literal("fiwmods")
                                .requires(source -> source.hasPermissionLevel(4))
                                .then(CommandManager.literal("reload")
                                        .executes(FiwModsCommand::reload))
                )
        );
    }

    private static int reload(CommandContext<ServerCommandSource> ctx) {
        WhitelistConfig.getInstance().load();
        ctx.getSource().sendFeedback(
                () -> Text.literal("[FiwModsAPI] Whitelist reloaded successfully."),
                true
        );
        FiwModsApi.LOGGER.info("[FiwModsAPI] Whitelist reloaded by {}", ctx.getSource().getName());
        return 1;
    }

    private FiwModsCommand() {}
}
