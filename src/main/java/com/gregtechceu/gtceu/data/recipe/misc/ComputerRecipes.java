package com.gregtechceu.gtceu.data.recipe.misc;

import com.gregtechceu.gtceu.api.machine.multiblock.CleanroomType;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.data.recipe.CustomTags;

import net.minecraft.data.recipes.RecipeOutput;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;
import static com.gregtechceu.gtceu.common.data.GTBlocks.*;
import static com.gregtechceu.gtceu.common.data.GTItems.*;
import static com.gregtechceu.gtceu.common.data.GTMachines.*;
import static com.gregtechceu.gtceu.common.data.GTMaterials.*;
import static com.gregtechceu.gtceu.common.data.GTRecipeTypes.*;
import static com.gregtechceu.gtceu.common.data.machines.GTResearchMachines.*;

public class ComputerRecipes {

    public static void init(RecipeOutput provider) {
        ASSEMBLER_RECIPES.recipeBuilder("basic_data_access_hatch")
                .inputItems(ITEM_IMPORT_BUS[HV])
                .inputItems(TOOL_DATA_STICK, 4)
                .inputItems(CustomTags.HV_CIRCUITS, 4)
                .outputItems(BASIC_DATA_ACCESS_HATCH)
                .inputFluids(Polyethylene, L * 2)
                .cleanroom(CleanroomType.CLEANROOM)
                .duration(200).EUt(VA[HV])
                .addMaterialInfo(true).save(provider);

        ASSEMBLER_RECIPES.recipeBuilder("data_access_hatch")
                .inputItems(ITEM_IMPORT_BUS[EV])
                .inputItems(TOOL_DATA_STICK, 4)
                .inputItems(CustomTags.EV_CIRCUITS, 4)
                .outputItems(DATA_ACCESS_HATCH)
                .inputFluids(Polytetrafluoroethylene, L * 2)
                .cleanroom(CleanroomType.CLEANROOM)
                .duration(200).EUt(VA[EV])
                .addMaterialInfo(true).save(provider);

        ASSEMBLER_RECIPES.recipeBuilder("wireless_transmitter_cover")
                .inputItems(plate, EnderPearl)
                .inputItems(foil, AnnealedCopper)
                .inputItems(EMITTER_MV)
                .inputItems(wireFine, Platinum)
                .inputFluids(SolderingAlloy, L)
                .outputItems(COVER_WIRELESS_TRANSMITTER)
                .duration(1000).EUt(VA[MV])
                .addMaterialInfo(true).save(provider);

        ASSEMBLER_RECIPES.recipeBuilder("text_module")
                .inputItems(PLASTIC_CIRCUIT_BOARD)
                .inputItems(foil, Steel, 4)
                .inputItems(wireFine, RedAlloy, 4)
                .inputItems(CustomTags.MV_CIRCUITS)
                .inputFluids(SolderingAlloy, L)
                .outputItems(TEXT_MODULE)
                .duration(1000).EUt(VA[MV])
                .addMaterialInfo(true).save(provider);

        ASSEMBLER_RECIPES.recipeBuilder("image_module")
                .inputItems(PLASTIC_CIRCUIT_BOARD)
                .inputItems(foil, Electrum, 4)
                .inputItems(wireFine, Silver, 4)
                .inputItems(CustomTags.MV_CIRCUITS)
                .inputFluids(SolderingAlloy, L)
                .outputItems(IMAGE_MODULE)
                .duration(1000).EUt(VA[MV])
                .addMaterialInfo(true).save(provider);

        ASSEMBLER_RECIPES.recipeBuilder("monitor_casing")
                .inputItems(HULL[MV])
                .inputItems(COVER_SCREEN)
                .inputItems(plate, Glass, 4)
                .inputItems(wireFine, RedAlloy, 4)
                .inputFluids(Glowstone, L)
                .outputItems(MONITOR, ConfigHolder.INSTANCE.recipes.casingsPerCraft)
                .duration(1000).EUt(VA[MV])
                .addMaterialInfo(true).save(provider);
        ASSEMBLER_RECIPES.recipeBuilder("advanced_monitor_casing")
                .inputItems(MONITOR)
                .inputItems(CustomTags.HV_CIRCUITS)
                .inputItems(plate, StainlessSteel, 4)
                .inputFluids(SolderingAlloy, L)
                .outputItems(ADVANCED_MONITOR, 1)
                .duration(1000).EUt(VA[HV])
                .addMaterialInfo(true).save(provider);

        ASSEMBLER_RECIPES.recipeBuilder("high_power_casing")
                .inputItems(frameGt, Iridium)
                .inputItems(plate, Iridium, 6)
                .inputItems(CustomTags.IV_CIRCUITS)
                .inputItems(wireFine, Cobalt, 16)
                .inputItems(wireFine, Copper, 16)
                .inputItems(wireGtSingle, NiobiumTitanium, 2)
                .outputItems(HIGH_POWER_CASING,
                        ConfigHolder.INSTANCE.recipes.casingsPerCraft)
                .duration(100).EUt(VA[IV])
                .addMaterialInfo(true).save(provider);

        ASSEMBLER_RECIPES.recipeBuilder("computer_casing")
                .inputItems(frameGt, Iridium)
                .inputItems(plate, Iridium, 6)
                .inputItems(CustomTags.LuV_CIRCUITS)
                .inputItems(wireFine, Cobalt, 32)
                .inputItems(wireFine, Copper, 32)
                .inputItems(wireGtSingle, VanadiumGallium, 2)
                .outputItems(COMPUTER_CASING,
                        ConfigHolder.INSTANCE.recipes.casingsPerCraft)
                .duration(200).EUt(VA[LuV])
                .addMaterialInfo(true).save(provider);

        ASSEMBLER_RECIPES.recipeBuilder("advanced_computer_casing")
                .inputItems(COMPUTER_CASING.asStack())
                .inputItems(CustomTags.ZPM_CIRCUITS)
                .inputItems(wireFine, Cobalt, 64)
                .inputItems(wireFine, Electrum, 64)
                .inputItems(wireGtSingle, IndiumTinBariumTitaniumCuprate, 4)
                .outputItems(ADVANCED_COMPUTER_CASING)
                .duration(200).EUt(VA[LuV])
                .addMaterialInfo(true).save(provider);

        ASSEMBLER_RECIPES.recipeBuilder("computer_heat_vent")
                .inputItems(frameGt, StainlessSteel)
                .inputItems(ELECTRIC_MOTOR_IV, 2)
                .inputItems(rotor, StainlessSteel, 2)
                .inputItems(pipeTinyFluid, StainlessSteel, 16)
                .inputItems(plate, Copper, 16)
                .inputItems(wireGtSingle, SamariumIronArsenicOxide)
                .outputItems(COMPUTER_HEAT_VENT,
                        ConfigHolder.INSTANCE.recipes.casingsPerCraft)
                .duration(100).EUt(VA[EV])
                .addMaterialInfo(true).save(provider);

        ASSEMBLER_RECIPES.recipeBuilder("optical_pipe")
                .inputItems(wireFine, BorosilicateGlass, 8)
                .inputItems(foil, Silver, 8)
                .inputFluids(Polytetrafluoroethylene, L)
                .cleanroom(CleanroomType.CLEANROOM)
                .outputItems(OPTICAL_PIPES[0])
                .duration(100).EUt(VA[IV])
                .addMaterialInfo(true).save(provider);

        ASSEMBLER_RECIPES.recipeBuilder("laser_cable")
                .inputItems(CASING_LAMINATED_GLASS.asStack(1))
                .inputItems(foil, Osmiridium, 2)
                .inputFluids(Polytetrafluoroethylene, L)
                .outputItems(LASER_PIPES[0])
                .cleanroom(CleanroomType.CLEANROOM)
                .duration(100).EUt(VA[IV])
                .addMaterialInfo(true).save(provider);
    }
}
