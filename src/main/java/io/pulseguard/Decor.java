package io.pulseguard;

import java.util.Locale;
import java.util.Objects;
import net.kyori.adventure.util.TriState;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/** Explicit, persistent decoration edits by an administrator. No listeners or scheduled work. */
final class Decor {
    private Decor() {}
    static final NamespacedKey OWNER =
            Objects.requireNonNull(NamespacedKey.fromString("pulseguard:decor_tick_v1"));
    private static final String TAG = "pulse.static";
    enum Action { PREVIEW, FREEZE, THAW }
    enum Result { SKIP, ELIGIBLE, OWNED, FROZEN, THAWED, RELEASED, CONFLICT, FAILED }

    private static boolean eligible(ArmorStand stand) {
        return stand.getScoreboardTags().contains(TAG)
                && stand.canTick() && stand.isValid() && !stand.isDead() && stand.isPersistent()
                && stand.isMarker() && stand.isInvulnerable() && !stand.hasGravity()
                && stand.isEmpty() && !stand.isInsideVehicle() && !stand.isLeashed()
                && !stand.isSwimming() && !stand.isGliding()
                && stand.getVelocity().lengthSquared() == 0.0 && stand.getFallDistance() == 0.0f
                && stand.getFireTicks() <= 0 && stand.getVisualFire() != TriState.TRUE
                && stand.getFreezeTicks() == 0 && !stand.isInWater()
                && !stand.isInLava() && !stand.isInBubbleColumn()
                && stand.getActivePotionEffects().isEmpty();
    }

    // A copied entity with another UUID must never inherit a previous owner's thaw permission.
    static Result apply(ArmorStand stand, Action action) {
        PersistentDataContainer data = stand.getPersistentDataContainer();
        if (data.has(OWNER)) {
            if (!data.has(OWNER, PersistentDataType.STRING)
                    || !stand.getUniqueId().toString().equals(data.get(OWNER, PersistentDataType.STRING)))
                return Result.CONFLICT;
            // Recovery intentionally does not depend on the tag or the original eligibility.
            if (action != Action.THAW) return Result.OWNED;
            boolean ticking = stand.canTick();
            if (!ticking) stand.setCanTick(true);
            if (!stand.canTick()) return Result.FAILED;
            data.remove(OWNER);
            return ticking ? Result.RELEASED : Result.THAWED;
        }
        if (action == Action.THAW || !eligible(stand)) return Result.SKIP;
        if (action == Action.PREVIEW) return Result.ELIGIBLE;

        // Write recovery data first. On setter failure only forget ownership if ticking is confirmed.
        data.set(OWNER, PersistentDataType.STRING, stand.getUniqueId().toString());
        try {
            stand.setCanTick(false);
            if (!stand.canTick()) return Result.FROZEN;
        } catch (RuntimeException failure) {
            if (!stand.canTick()) stand.setCanTick(true);
            if (stand.canTick()) data.remove(OWNER);
            throw failure;
        }
        data.remove(OWNER);
        return Result.FAILED;
    }

    // Parent command already checks pulseguard.admin on the server thread.
    static void command(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("请由管理员在目标区块内执行静态装饰命令。");
            return;
        }
        Action action = args.length == 2 ? switch (args[1].toLowerCase(Locale.ROOT)) {
            case "preview" -> Action.PREVIEW;
            case "freeze" -> Action.FREEZE;
            case "thaw" -> Action.THAW;
            default -> null;
        } : null;
        if (action == null) {
            sender.sendMessage("/pulse decor <preview|freeze|thaw> 仅处理当前区块。请先预览。");
            return;
        }
        Location here = player.getLocation();
        World world = player.getWorld();
        int x = here.getBlockX() >> 4, z = here.getBlockZ() >> 4;
        if (!world.isChunkLoaded(x, z)) {
            sender.sendMessage("当前区块尚未加载，未处理。");
            return;
        }
        Chunk chunk = world.getChunkAt(x, z, false);
        if (!chunk.isEntitiesLoaded()) {
            sender.sendMessage("区块实体尚未就绪，未处理。");
            return;
        }
        int total = 0, eligible = 0, owned = 0, frozen = 0, thawed = 0, released = 0, conflicts = 0, failed = 0;
        for (Entity entity : chunk.getEntities()) {
            if (!(entity instanceof ArmorStand stand)) continue;
            total++;
            try {
                switch (apply(stand, action)) {
                    case ELIGIBLE -> eligible++;
                    case OWNED -> owned++;
                    case FROZEN -> frozen++;
                    case THAWED -> thawed++;
                    case RELEASED -> released++;
                    case CONFLICT -> conflicts++;
                    case FAILED -> failed++;
                    case SKIP -> { }
                }
            } catch (RuntimeException ex) {
                failed++;
            }
        }
        String summary = switch (action) {
            case PREVIEW -> "符合 pulse.static 冻结条件 " + eligible + "，插件持有标记 " + owned + "，未修改。";
            case FREEZE -> "新冻结 " + frozen + "，已持有标记 " + owned + "。改动会保存，卸载前请在这里执行 /pulse decor thaw。";
            case THAW -> "已恢复 tick " + thawed + "，已在运行并清除本插件标记 " + released + "。";
        };
        sender.sendMessage(world.getName() + " 区块 (" + x + ", " + z + ") 盔甲架 " + total + "。"
                + summary + " 标记冲突 " + conflicts + "，失败 " + failed + "。");
        if (failed > 0) sender.sendMessage("部分状态未能确认，请先检查，再在本区块执行 /pulse decor thaw 恢复。");
    }
}
