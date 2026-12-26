package com.gregtechceu.gtceu.api.recipe;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.gametest.util.TestUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.testframework.annotation.TestHolder;

import java.util.Set;

@PrefixGameTestTemplate(false)
@GameTestHolder(GTCEu.MOD_ID)
public class RecipeVoltageCapTest {

    private static GTRecipeType CAP_RECIPE_TYPE;
    private static int previousMaxRecipeTier;

    @BeforeBatch(batch = "RecipeVoltageCap")
    public static void prepare(ServerLevel level) {
        previousMaxRecipeTier = ConfigHolder.INSTANCE.machines.maxRecipeTier;
        ConfigHolder.INSTANCE.machines.maxRecipeTier = GTValues.EV;
        CAP_RECIPE_TYPE = TestUtils.createRecipeType("recipe_voltage_cap", GTRecipeTypes.LARGE_CHEMICAL_RECIPES);

        CAP_RECIPE_TYPE.getAdditionHandler().beginStaging();
        addRecipe("ev", Items.CYAN_BED, new ItemStack(Items.CYAN_BED), GTValues.V[GTValues.EV]);
        addRecipe("ev_with_iv_battery_output", Items.PURPLE_BED, GTItems.BATTERY_IV_VANADIUM.asStack(),
                GTValues.V[GTValues.EV]);
        addRecipe("iv", Items.BROWN_BED, new ItemStack(Items.BROWN_BED), GTValues.V[GTValues.IV]);
        CAP_RECIPE_TYPE.getAdditionHandler().completeStaging();
    }

    @AfterBatch(batch = "RecipeVoltageCap")
    public static void restoreVoltageCap(ServerLevel level) {
        ConfigHolder.INSTANCE.machines.maxRecipeTier = previousMaxRecipeTier;
    }

    private static void addRecipe(String name, Item input, ItemStack output, long eut) {
        CAP_RECIPE_TYPE.getAdditionHandler().addStaging(CAP_RECIPE_TYPE
                .recipeBuilder(GTCEu.id("voltage_cap_" + name))
                .inputItems(new ItemStack(input))
                .outputItems(output)
                .EUt(eut)
                .duration(16)
                .build());
    }

    private record BusHolder(ItemBusPartMachine inputBus, ItemBusPartMachine outputBus,
                             WorkableElectricMultiblockMachine controller) {}

    private static BusHolder getBussesAndForm(GameTestHelper helper) {
        WorkableElectricMultiblockMachine controller = (WorkableElectricMultiblockMachine) helper
                .getBlockEntity(new BlockPos(1, 2, 0));
        assert controller != null;
        TestUtils.formMultiblock(helper, controller);
        controller.setRecipeType(CAP_RECIPE_TYPE);
        ItemBusPartMachine inputBus = (ItemBusPartMachine) helper.getBlockEntity(new BlockPos(2, 1, 0));
        ItemBusPartMachine outputBus = (ItemBusPartMachine) helper.getBlockEntity(new BlockPos(0, 1, 0));
        return new BusHolder(inputBus, outputBus, controller);
    }

    @TestHolder
    @GameTest(template = "energy/lcr_ev_mv", batch = "RecipeVoltageCap", setupTicks = 10L)
    public static void evVoltageRecipeRunsAtCapTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus.getInventory().setStackInSlot(0, new ItemStack(Items.CYAN_BED));

        helper.succeedOnTickWhen(17, () -> helper.assertTrue(
                TestUtils.isItemStackEqual(busHolder.outputBus.getInventory().getStackInSlot(0),
                        new ItemStack(Items.CYAN_BED)),
                "EV voltage recipe did not run at the EV cap"));
    }

    @TestHolder
    @GameTest(template = "energy/lcr_ev_mv", batch = "RecipeVoltageCap", setupTicks = 10L)
    public static void evVoltageRecipeCanOutputIVBatteryTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus.getInventory().setStackInSlot(0, new ItemStack(Items.PURPLE_BED));

        helper.succeedOnTickWhen(17, () -> helper.assertTrue(
                TestUtils.isItemStackEqual(busHolder.outputBus.getInventory().getStackInSlot(0),
                        GTItems.BATTERY_IV_VANADIUM.asStack()),
                "EV voltage recipe that outputs an IV battery was blocked by the voltage cap"));
    }

    @TestHolder
    @GameTest(template = "energy/lcr_2x_ev", batch = "RecipeVoltageCap", setupTicks = 10L)
    public static void ivVoltageRecipeIsBlockedWithMultipleEVHatchesTest(GameTestHelper helper) {
        BusHolder busHolder = getBussesAndForm(helper);
        busHolder.inputBus.getInventory().setStackInSlot(0, new ItemStack(Items.BROWN_BED));

        helper.onEachTick(() -> helper.assertFalse(
                TestUtils.isItemStackEqual(busHolder.outputBus.getInventory().getStackInSlot(0),
                        new ItemStack(Items.BROWN_BED)),
                "IV voltage recipe ran even though the configured recipe tier cap is EV"));
        TestUtils.succeedAfterTest(helper);
    }

    @TestHolder
    @GameTest(template = "energy/lcr_ev_mv", batch = "RecipeVoltageCap")
    public static void fusionRecipesAreBlockedTest(GameTestHelper helper) {
        GTRecipeType fusionType = GTRecipeTypes.FUSION_RECIPES.value();
        Set<GTRecipe> fusionRecipes = fusionType.getRecipesInCategory(fusionType.getCategory());
        helper.assertFalse(fusionRecipes.isEmpty(), "Expected at least one fusion recipe to be resident");
        for (GTRecipe recipe : fusionRecipes) {
            helper.assertFalse(RecipeHelper.isRecipeVoltageAllowed(recipe),
                    "Fusion recipe should be blocked by the EV recipe voltage cap: " + recipe.getId());
        }
        helper.succeed();
    }
}
