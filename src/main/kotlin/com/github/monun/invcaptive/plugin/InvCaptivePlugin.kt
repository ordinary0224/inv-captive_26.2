package com.github.monun.invcaptive.plugin

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Firework
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.entity.ItemSpawnEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.inventory.InventoryAction
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.player.*
import org.bukkit.event.world.WorldSaveEvent
import org.bukkit.plugin.java.JavaPlugin
import java.io.File
import java.util.*
import kotlin.random.Random.Default.nextLong

/**
 * @author Noonmaru
 */
class InvCaptivePlugin : JavaPlugin(), Listener {

    private lateinit var slotsByType: EnumMap<Material, Int>

    private var seed = 0L

    override fun onEnable() {
        val seed = loadSeed().also { this.seed = it }

        server.pluginManager.registerEvents(this, this)
        loadInventory()

        val list = Material.values().filter { it.isBlock && !it.isAir }.shuffled(Random(seed))
        val count = InvCaptive.SLOT_COUNT

        val map = EnumMap<Material, Int>(Material::class.java)

        for (i in 0 until count) {
            map[list[i]] = i
        }

        this.slotsByType = map

        for (player in Bukkit.getOnlinePlayers()) {
            InvCaptive.patch(player)
        }
    }

    override fun onDisable() {
        save()
    }

    private fun loadSeed(): Long {
        val folder = dataFolder.also { it.mkdirs() }
        val file = File(folder, "config.yml")
        val config = YamlConfiguration()

        if (file.exists())
            config.load(file)

        if (config.contains("seed"))
            return config.getLong("seed")

        val seed = nextLong()
        config.set("seed", seed)
        config.save(file)

        return seed
    }

    private fun loadInventory() {
        val file = File(dataFolder, "inventory.yml").also { if (!it.exists()) return }
        val yaml = YamlConfiguration.loadConfiguration(file)
        InvCaptive.load(yaml)
    }

    private fun save() {
        val yaml = InvCaptive.save()
        val dataFolder = dataFolder.also { it.mkdirs() }
        val file = File(dataFolder, "inventory.yml")

        yaml.save(file)
    }

    @EventHandler
    fun onPlayerJoin(event: PlayerJoinEvent) {
        InvCaptive.patch(event.player)
    }

    @Suppress("UNUSED_PARAMETER")
    @EventHandler
    fun onPlayerQuit(event: PlayerQuitEvent) {
        // InvCaptive.save()는 YamlConfiguration을 만들어 돌려주기만 한다.
        // 파일에 쓰는 건 아래 private save() 쪽이라 그걸 불러야 실제로 저장된다.
        save()
    }

    @Suppress("UNUSED_PARAMETER")
    @EventHandler
    fun onWorldSave(event: WorldSaveEvent) {
        save()
    }

    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        event.currentItem?.let {
            if (it.type == Material.BARRIER) {
                event.isCancelled = true
                return
            }
        }

        if (event.action == InventoryAction.HOTBAR_SWAP) {
            val item = event.whoClicked.inventory.getItem(event.hotbarButton)
            if (item != null && item.type == Material.BARRIER) {
                event.isCancelled = true
            }
        }
    }

    @EventHandler
    fun onDropItem(event: PlayerDropItemEvent) {
        if (event.itemDrop.itemStack.type == Material.BARRIER) {
            event.isCancelled = true
        }
    }

    @EventHandler(ignoreCancelled = true)
    fun onBlockBreak(event: BlockBreakEvent) {
        slotsByType[event.block.type]?.let {
            if (InvCaptive.release(it)) {
                for (player in Bukkit.getOnlinePlayers()) {
                    player.world.spawn(player.location, Firework::class.java)
                }

                // 블록 이름은 translatable로 보내서 각 클라이언트가 자기 언어로 표시하게 한다.
                // (원본은 "block.minecraft." 접두사를 잘라낸 영문 키를 그대로 노출했었음)
                Bukkit.broadcast(
                    Component.text()
                        .append(Component.text(event.player.name, NamedTextColor.RED))
                        .append(Component.text("님이 "))
                        .append(Component.translatable(event.block.type, NamedTextColor.GOLD))
                        .append(Component.text(" 블록을 파괴하여 인벤토리 잠금이 한칸 해제되었습니다!"))
                        .build()
                )
            }
        }
    }

    @EventHandler
    fun onInteract(event: PlayerInteractEvent) {
        if (event.item?.type == Material.BARRIER) {
            event.isCancelled = true
        }
    }

    @EventHandler
    fun onItemSpawn(event: ItemSpawnEvent) {
        val item = event.entity.itemStack

        if (item.type == Material.BARRIER) {
            event.isCancelled = true
        }
    }

    @EventHandler
    fun onSwap(event: PlayerSwapHandItemsEvent) {
        if (event.offHandItem.type == Material.BARRIER || event.mainHandItem.type == Material.BARRIER) {
            event.isCancelled = true
        }
    }

    @EventHandler
    fun onPlayerDeath(event: PlayerDeathEvent) {
        event.keepInventory = true

        val drops = event.drops
        drops.clear()

        val inventory = event.entity.inventory
        for (i in 0 until inventory.count()) {
            inventory.getItem(i)?.let { itemStack ->
                if (itemStack.type != Material.BARRIER) {
                    event.drops += itemStack
                    inventory.setItem(i, null)
                }
            }
        }
    }

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (args.isNotEmpty()) {
            when (args[0].lowercase()) {
                "blocks" -> {
                    sendBlockList(sender)
                    return true
                }
                "verify" -> {
                    sendVerify(sender)
                    return true
                }
            }
        }

        InvCaptive.captive()

        return true
    }

    override fun onTabComplete(
        sender: CommandSender,
        command: Command,
        label: String,
        args: Array<out String>
    ): List<String> {
        return if (args.size == 1) {
            listOf("blocks", "verify").filter { it.startsWith(args[0], ignoreCase = true) }
        } else {
            emptyList()
        }
    }

    /**
     * 현재 시드로 당첨된 블록 목록을 슬롯 순서로 출력한다. (테스트 보조용)
     *
     * 어떤 블록이 어떤 칸을 여는지는 config.yml의 seed로 결정되는데,
     * 전체 블록 종류가 1000개가 넘어서 눈으로 찾는 게 사실상 불가능하다.
     */
    private fun sendBlockList(sender: CommandSender) {
        val entries = slotsByType.entries.sortedBy { it.value }

        sender.sendMessage(
            Component.text("잠금 해제 블록 ${entries.size}종 — 시드 ", NamedTextColor.YELLOW)
                .append(Component.text(seed.toString(), NamedTextColor.GRAY))
        )

        for ((material, slot) in entries) {
            val locked = InvCaptive.isLocked(slot)

            sender.sendMessage(
                Component.text()
                    .append(Component.text("[$slot] ", NamedTextColor.DARK_GRAY))
                    .append(Component.text(slotLabel(slot).padEnd(10), NamedTextColor.AQUA))
                    .append(Component.text(" → ", NamedTextColor.DARK_GRAY))
                    .append(Component.translatable(material, NamedTextColor.GOLD))
                    .append(
                        if (locked) Component.text("  잠김", NamedTextColor.RED)
                        else Component.text("  해제됨", NamedTextColor.GREEN)
                    )
                    .build()
            )
        }
    }

    /**
     * 접속한 플레이어들의 인벤토리 내부가 정말 공용 객체를 가리키는지 출력한다.
     *
     * 객체 신원(identity hash)이 일치하면 공유가 성립한다. 계정을 두 개 띄우지 않고도
     * 확인할 수 있어서, 갑옷을 실제로 입어보는 것보다 확실하다.
     */
    private fun sendVerify(sender: CommandSender) {
        val players = Bukkit.getOnlinePlayers()

        if (players.isEmpty()) {
            sender.sendMessage(Component.text("접속 중인 플레이어가 없습니다.", NamedTextColor.RED))
            return
        }

        var allOk = true

        for (player in players) {
            sender.sendMessage(Component.text(player.name, NamedTextColor.YELLOW))

            for (check in InvCaptive.verify(player)) {
                if (!check.ok) allOk = false

                sender.sendMessage(
                    Component.text()
                        .append(Component.text("  ${check.name.padEnd(22)}", NamedTextColor.AQUA))
                        .append(Component.text("@%08x".format(check.actual), NamedTextColor.GRAY))
                        .append(Component.text(if (check.ok) " == " else " != ", NamedTextColor.DARK_GRAY))
                        .append(Component.text("@%08x".format(check.expected), NamedTextColor.GRAY))
                        .append(
                            if (check.ok) Component.text("  OK", NamedTextColor.GREEN)
                            else Component.text("  FAIL", NamedTextColor.RED)
                        )
                        .build()
                )
            }
        }

        sender.sendMessage(
            if (allOk) Component.text(
                "모든 플레이어(${players.size}명)가 공용 인벤토리를 가리킵니다. 공유 정상.",
                NamedTextColor.GREEN
            ) else Component.text(
                "공용 객체를 가리키지 않는 플레이어가 있습니다. patch() 실패.",
                NamedTextColor.RED
            )
        )
    }

    /** 슬롯 번호를 사람이 읽을 수 있는 위치 이름으로. */
    private fun slotLabel(slot: Int): String = when {
        slot < 9 -> "핫바 ${slot + 1}"
        slot < 36 -> "가방 ${(slot - 9) / 9 + 1}행 ${(slot - 9) % 9 + 1}열"
        slot == 36 -> "신발"
        slot == 37 -> "바지"
        slot == 38 -> "갑옷"
        slot == 39 -> "투구"
        else -> "왼손"
    }
}