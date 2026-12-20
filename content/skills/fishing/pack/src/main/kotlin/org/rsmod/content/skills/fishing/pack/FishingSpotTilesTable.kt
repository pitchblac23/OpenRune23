package org.rsmod.content.skills.fishing.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType
import dev.openrune.pack.columnCoord
import org.rsmod.map.CoordGrid

/** Every tile a fishing spot npc type can move between; types without rows never move. */
object FishingSpotTilesTable {
    const val COL_SPOT = 0
    const val COL_COORDS = 1

    fun fishingSpotTile() = dbTable("dbtable.fishing_spot_tile", serverOnly = true) {
        column("spot", COL_SPOT, VarType.NPC)
        column("coords", COL_COORDS, VarType.COORDGRID)

        fun tile(row: String, spot: String, x: Int, z: Int) =
            row(row) {
                columnRSCM(COL_SPOT, spot)
                columnCoord(COL_COORDS, CoordGrid(x, z))
            }

        val lumbridgeSwamp = "npc.0_50_49_saltfish"
        tile("dbrow.fishing_spot_tile_lumbridge_swamp_1", lumbridgeSwamp, 3246, 3155)
        tile("dbrow.fishing_spot_tile_lumbridge_swamp_2", lumbridgeSwamp, 3245, 3152)
        tile("dbrow.fishing_spot_tile_lumbridge_swamp_3", lumbridgeSwamp, 3244, 3150)
        tile("dbrow.fishing_spot_tile_lumbridge_swamp_4", lumbridgeSwamp, 3242, 3148)
        tile("dbrow.fishing_spot_tile_lumbridge_swamp_5", lumbridgeSwamp, 3241, 3148)
        tile("dbrow.fishing_spot_tile_lumbridge_swamp_6", lumbridgeSwamp, 3240, 3147)
        tile("dbrow.fishing_spot_tile_lumbridge_swamp_7", lumbridgeSwamp, 3240, 3146)
        tile("dbrow.fishing_spot_tile_lumbridge_swamp_8", lumbridgeSwamp, 3242, 3143)

        val lumbridge = "npc.0_50_50_freshfish"
        tile("dbrow.fishing_spot_tile_lumbridge_1", lumbridge, 3238, 3255)
        tile("dbrow.fishing_spot_tile_lumbridge_2", lumbridge, 3238, 3254)
        tile("dbrow.fishing_spot_tile_lumbridge_3", lumbridge, 3238, 3252)
        tile("dbrow.fishing_spot_tile_lumbridge_4", lumbridge, 3238, 3251)
        tile("dbrow.fishing_spot_tile_lumbridge_5", lumbridge, 3239, 3244)
        tile("dbrow.fishing_spot_tile_lumbridge_6", lumbridge, 3239, 3243)
        tile("dbrow.fishing_spot_tile_lumbridge_7", lumbridge, 3239, 3242)
        tile("dbrow.fishing_spot_tile_lumbridge_8", lumbridge, 3239, 3241)

        val alKharid = "npc.0_51_49_saltfish"
        tile("dbrow.fishing_spot_tile_al_kharid_1", alKharid, 3277, 3139)
        tile("dbrow.fishing_spot_tile_al_kharid_2", alKharid, 3276, 3140)
        tile("dbrow.fishing_spot_tile_al_kharid_3", alKharid, 3268, 3147)
        tile("dbrow.fishing_spot_tile_al_kharid_4", alKharid, 3267, 3148)
        tile("dbrow.fishing_spot_tile_al_kharid_5", alKharid, 3266, 3148)

        val barbarianVillage = "npc.0_48_53_freshfish"
        tile("dbrow.fishing_spot_tile_barbarian_village_1", barbarianVillage, 3104, 3424)
        tile("dbrow.fishing_spot_tile_barbarian_village_2", barbarianVillage, 3104, 3425)
        tile("dbrow.fishing_spot_tile_barbarian_village_3", barbarianVillage, 3110, 3432)
        tile("dbrow.fishing_spot_tile_barbarian_village_4", barbarianVillage, 3110, 3433)
        tile("dbrow.fishing_spot_tile_barbarian_village_5", barbarianVillage, 3110, 3434)

        val draynor = "npc.0_48_50_saltfish"
        tile("dbrow.fishing_spot_tile_draynor_1", draynor, 3085, 3231)
        tile("dbrow.fishing_spot_tile_draynor_2", draynor, 3085, 3230)
        tile("dbrow.fishing_spot_tile_draynor_3", draynor, 3086, 3228)
        tile("dbrow.fishing_spot_tile_draynor_4", draynor, 3086, 3227)

        val portSarim = "npc.0_46_49_saltfish"
        tile("dbrow.fishing_spot_tile_port_sarim_1", portSarim, 2992, 3146)
        tile("dbrow.fishing_spot_tile_port_sarim_2", portSarim, 2995, 3154)
        tile("dbrow.fishing_spot_tile_port_sarim_3", portSarim, 2996, 3158)
        tile("dbrow.fishing_spot_tile_port_sarim_4", portSarim, 2996, 3159)
        tile("dbrow.fishing_spot_tile_port_sarim_5", portSarim, 2990, 3169)
        tile("dbrow.fishing_spot_tile_port_sarim_6", portSarim, 2986, 3176)
        tile("dbrow.fishing_spot_tile_port_sarim_7", portSarim, 2986, 3177)
        tile("dbrow.fishing_spot_tile_port_sarim_8", portSarim, 2985, 3179)
    }
}
