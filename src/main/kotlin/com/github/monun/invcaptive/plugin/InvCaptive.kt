package com.github.monun.invcaptive.plugin

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import net.minecraft.core.NonNullList
import net.minecraft.world.entity.EntityEquipment
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.craftbukkit.entity.CraftPlayer
import org.bukkit.craftbukkit.inventory.CraftItemStack
import org.bukkit.entity.Player
import java.util.EnumMap
import kotlin.math.min
import org.bukkit.inventory.ItemStack as BukkitItemStack

/**
 * 모든 플레이어가 공유하는 단 하나의 인벤토리.
 *
 * 1.16.5에서는 NMS PlayerInventory 안의 리스트 4개(items / armor / extraSlots / f)를
 * 리플렉션으로 바꿔치기했다. 26.2에서는 구조가 바뀌어 공유 대상이 두 개다.
 *
 *   - [items]          : 본체 36칸 (Inventory.items)
 *   - [equipmentItems] : 방어구 + 오프핸드 (EntityEquipment.items)
 *
 * @author Noonmaru
 */
object InvCaptive {

    /** 인벤토리 본체 36칸. */
    private val items: NonNullList<ItemStack> =
        NonNullList.withSize(Inventory.INVENTORY_SIZE, ItemStack.EMPTY)

    /**
     * 방어구 + 오프핸드를 담는 공용 맵.
     *
     * EntityEquipment 객체 자체가 아니라 그 **내부 맵**을 공유한다는 점이 중요하다.
     * 이유는 [patch] 주석 참고.
     */
    private val equipmentItems = EnumMap<EquipmentSlot, ItemStack>(EquipmentSlot::class.java)

    /** 장비 슬롯 시작 번호(36). 이 앞은 전부 본체 슬롯이다. */
    private val EQUIPMENT_BEGIN = Inventory.INVENTORY_SIZE

    /**
     * 잠금 대상 슬롯 수 = 36(본체) + 4(방어구) + 1(오프핸드) = 41.
     *
     * 26.2에는 BODY(41)·SADDLE(42) 슬롯이 새로 생겼지만 플레이어 인벤토리 화면에
     * 나타나지 않으므로 잠금 대상에서 제외한다. 원본과 동일한 41칸을 유지한다.
     */
    val SLOT_COUNT = Inventory.SLOT_OFFHAND + 1

    private const val ITEMS = "items"
    private const val EQUIPMENT = "equipment"

    /** 잠금이 풀린 칸에 넣어줄 보상 아이템. */
    private val releaseSlotItem: ItemStack = CraftItemStack.asNMSCopy(
        BukkitItemStack(Material.GOLDEN_APPLE).apply {
            editMeta { meta ->
                meta.displayName(
                    Component.text("새로운 인벤토리", NamedTextColor.GOLD)
                        .decoration(TextDecoration.ITALIC, false)
                )
            }
        }
    )

    /** 슬롯 번호(36~42)를 장비 슬롯으로 변환. 본체 슬롯이면 null. */
    private fun equipmentSlotAt(slot: Int): EquipmentSlot? =
        Inventory.EQUIPMENT_SLOT_MAPPING.get(slot)

    private fun getEquipment(slot: Int): ItemStack =
        equipmentSlotAt(slot)?.let { equipmentItems[it] } ?: ItemStack.EMPTY

    private fun setEquipment(slot: Int, itemStack: ItemStack) {
        equipmentSlotAt(slot)?.let { equipmentItems[it] = itemStack }
    }

    // ------------------------------------------------------------------ 저장 / 불러오기

    fun load(yaml: YamlConfiguration) {
        val itemMaps = yaml.getMapList(ITEMS)
        for (i in 0 until min(items.size, itemMaps.size)) {
            items[i] = itemMaps[i].toNMSItemStack()
        }

        val equipmentMaps = yaml.getMapList(EQUIPMENT)
        for (i in 0 until min(SLOT_COUNT - EQUIPMENT_BEGIN, equipmentMaps.size)) {
            setEquipment(EQUIPMENT_BEGIN + i, equipmentMaps[i].toNMSItemStack())
        }
    }

    fun save(): YamlConfiguration {
        val yaml = YamlConfiguration()

        yaml.set(ITEMS, items.map { it.toSerializedMap() })
        yaml.set(EQUIPMENT, (EQUIPMENT_BEGIN until SLOT_COUNT).map { getEquipment(it).toSerializedMap() })

        return yaml
    }

    @Suppress("UNCHECKED_CAST")
    private fun Map<*, *>.toNMSItemStack(): ItemStack =
        CraftItemStack.asNMSCopy(BukkitItemStack.deserialize(this as Map<String, Any>))

    private fun ItemStack.toSerializedMap(): Map<String, Any> =
        CraftItemStack.asCraftMirror(this).serialize()

    // ------------------------------------------------------------------ 핵심 트릭

    /**
     * 접속한 플레이어의 인벤토리 내부를 공용 객체로 바꿔치기한다.
     *
     * **주의: EntityEquipment 객체 자체를 갈아끼우면 안 된다.**
     *
     * 플레이어는 [EntityEquipment]가 아니라 하위 클래스인 PlayerEquipment를 쓰는데,
     * 이 클래스는 특정 플레이어에 묶여서 MAINHAND 요청을 그 플레이어의
     * `inventory.getSelectedItem()`으로 넘겨준다. 객체를 통째로 교체하면 이 처리가
     * 사라져서 주손이 항상 빈손으로 읽히고, 블록 설치·아이템 사용이 전부 죽는다.
     *
     * 그래서 PlayerEquipment 인스턴스는 각자 것을 그대로 두고,
     * 그 안의 EnumMap만 공용으로 바꿔서 방어구·오프핸드를 공유한다.
     * (MAINHAND는 애초에 이 맵에 저장되지 않으므로 영향받지 않는다)
     */
    fun patch(player: Player) {
        val serverPlayer = (player as CraftPlayer).handle

        serverPlayer.inventory.setField(Inventory::class.java, "items", items)

        val equipment = serverPlayer.getField(LivingEntity::class.java, "equipment")
        equipment.setField(EntityEquipment::class.java, "items", equipmentItems)
    }

    /** [verify] 결과 한 줄. */
    class FieldCheck(val name: String, val actual: Int, val expected: Int) {
        val ok get() = actual == expected
    }

    /**
     * 이 플레이어의 인벤토리 내부가 실제로 공용 객체를 가리키는지 확인한다.
     *
     * 공유 여부를 아이템으로 눈대중하는 것보다 확실한 검증이다. 접속한 모든 플레이어가
     * 같은 [patch]를 거치므로, 한 명이라도 공용 객체를 가리키고 있으면 나머지도
     * 같은 객체를 가리킨다는 게 보장된다.
     */
    fun verify(player: Player): List<FieldCheck> {
        val serverPlayer = (player as CraftPlayer).handle

        val playerItems = serverPlayer.inventory.getField(Inventory::class.java, "items")
        val playerEquipment = serverPlayer.getField(LivingEntity::class.java, "equipment")
        val playerEquipmentItems = playerEquipment.getField(EntityEquipment::class.java, "items")

        return listOf(
            FieldCheck(
                "Inventory.items",
                System.identityHashCode(playerItems),
                System.identityHashCode(items)
            ),
            FieldCheck(
                "EntityEquipment.items",
                System.identityHashCode(playerEquipmentItems),
                System.identityHashCode(equipmentItems)
            )
        )
    }

    private fun Any.getField(declaringClass: Class<*>, name: String): Any =
        declaringClass.getDeclaredField(name).apply {
            isAccessible = true
        }.get(this)

    /**
     * private final 필드를 강제로 덮어쓴다.
     *
     * 필드가 선언된 클래스를 명시해야 한다. `equipment`는 ServerPlayer가 아니라
     * LivingEntity에 선언되어 있어서 getDeclaredField를 그쪽에서 찾아야 한다.
     *
     * 주의: JDK 26의 JEP 500부터 final 필드 변경 시 경고가 뜨고, 이후 릴리스에서는
     * 예외가 될 예정이다. 그때는 서버 실행 옵션에 다음을 붙여야 한다.
     *   --illegal-final-field-mutation=allow
     */
    private fun Any.setField(declaringClass: Class<*>, name: String, value: Any) {
        declaringClass.getDeclaredField(name).apply {
            isAccessible = true
        }.set(this, value)
    }

    // ------------------------------------------------------------------ 잠금 / 해제

    /** 인벤토리 전체를 배리어로 잠근다. 0번 칸 하나만 비워둔다. */
    fun captive() {
        val barrier = ItemStack(Items.BARRIER)

        items.replaceAll { barrier.copy() }
        for (slot in EQUIPMENT_BEGIN until SLOT_COUNT) {
            setEquipment(slot, barrier.copy())
        }
        items[0] = ItemStack.EMPTY

        for (player in Bukkit.getOnlinePlayers()) {
            player.updateInventory()
        }
    }

    /** 해당 슬롯이 아직 배리어로 잠겨 있는지. */
    fun isLocked(slot: Int): Boolean {
        val stack = if (slot < EQUIPMENT_BEGIN) items[slot] else getEquipment(slot)
        return stack.item == Items.BARRIER
    }

    /** 해당 슬롯이 배리어로 잠겨 있으면 풀어준다. 이미 풀린 칸이면 false. */
    fun release(slot: Int): Boolean {
        if (!isLocked(slot)) return false

        if (slot < EQUIPMENT_BEGIN) {
            items[slot] = releaseSlotItem.copy()
        } else {
            setEquipment(slot, releaseSlotItem.copy())
        }
        return true
    }
}
