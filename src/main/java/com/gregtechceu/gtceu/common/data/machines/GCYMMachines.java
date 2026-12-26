package com.gregtechceu.gtceu.common.data.machines;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.multiblock.Predicates;
import com.gregtechceu.gtceu.api.multiblock.pattern.MultiblockPatternBuilder;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.gcym.*;
import com.gregtechceu.gtceu.utils.lang.FormattingUtil;
import com.gregtechceu.gtceu.utils.lang.GTCommonComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.IntSyncValue;

import java.util.Collections;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.*;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;
import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.*;
import static com.gregtechceu.gtceu.common.data.GCYMBlocks.*;
import static com.gregtechceu.gtceu.common.data.GCYMRecipeTypes.ALLOY_BLAST_RECIPES;
import static com.gregtechceu.gtceu.common.data.GTBlocks.*;
import static com.gregtechceu.gtceu.common.data.GTRecipeModifiers.*;
import static com.gregtechceu.gtceu.common.data.GTRecipeTypes.*;
import static com.gregtechceu.gtceu.common.data.machines.GTMachineUtils.*;
import static com.gregtechceu.gtceu.common.data.models.GTMachineModels.*;
import static com.gregtechceu.gtceu.common.registry.GTRegistration.REGISTRATE;

public class GCYMMachines {

    public static void init() {}

    public static final MachineEntry<MultiblockMachineDefinition> LARGE_PACKER = REGISTRATE
            .multiblock("large_packer", WorkableElectricMultiblockMachine::new)
            .lang("Large Packaging Machine")
            .tooltips(GTCommonComponents.CAN_PARALLEL)
            .tooltips(GTMachineUtils.availableRecipeTypesTooltip(PACKER_RECIPES))
            .rotationState(RotationState.ALL)
            .recipeType(GTRecipeTypes.PACKER_RECIPES)
            .recipeModifiers(GTRecipeModifiers.PARALLEL_HATCH, OC_NON_PERFECT_SUBTICK, BATCH_MODE)
            .appearanceBlock(CASING_TUNGSTENSTEEL_ROBUST)
            .pattern(definition -> MultiblockPatternBuilder.start(FRONT, UP, RIGHT)
                    .slice("XXX", "XXX", "XXX")
                    .slice("XXX", "XAX", "XXX")
                    .slice("XXX", "XAX", "XXX")
                    .slice("XXX", "XAX", "XXX")
                    .slice("XXX", "XAX", "XXX")
                    .slice("XXX", "XSX", "XXX")
                    .where('S', controller(definition))
                    .where('X', blocks(CASING_TUNGSTENSTEEL_ROBUST.get()).setMinGlobalLimited(30)
                            .and(Predicates.autoAbilities(definition.getRecipeTypes()))
                            .and(Predicates.autoAbilities(true, false, true)))
                    .where('A', Predicates.air())
                    .build())
            .workableCasingModel(GTCEu.id("block/casings/solid/machine_casing_robust_tungstensteel"),
                    GTCEu.id("block/multiblock/gcym/large_packer"))
            .register();

    public static final MachineEntry<MultiblockMachineDefinition> BLAST_ALLOY_SMELTER = REGISTRATE
            .multiblock("alloy_blast_smelter", CoilWorkableElectricMultiblockMachine::new)
            .lang("Alloy Blast Smelter")
            .tooltip(t -> {
                t.tooltip(GTMachineUtils.availableRecipeTypesTooltip(ALLOY_BLAST_RECIPES));
                t.tooltip(Text.lang("machine.gtceu.electric_blast_furnace.tooltip.0"));
                t.tooltip(Text.lang("machine.gtceu.electric_blast_furnace.tooltip.1"));
                t.tooltip(Text.lang("machine.gtceu.electric_blast_furnace.tooltip.2"));
                t.tooltip(Text.lang("machine.gtceu.electric_blast_furnace.tooltip.3"));
            })
            .rotationState(RotationState.ALL)
            .recipeType(ALLOY_BLAST_RECIPES)
            .recipeModifiers(GTRecipeModifiers::ebfOverclock)
            .appearanceBlock(CASING_HIGH_TEMPERATURE_SMELTING)
            .pattern(definition -> MultiblockPatternBuilder.start(FRONT, UP, RIGHT)
                    .slice("#XXX#", "#CCC#", "#GGG#", "#CCC#", "#XXX#")
                    .slice("XXXXX", "CAAAC", "GAAAG", "CAAAC", "XXXXX")
                    .slice("XXXXX", "CAAAC", "GAAAG", "CAAAC", "XXMXX")
                    .slice("XXXXX", "CAAAC", "GAAAG", "CAAAC", "XXXXX")
                    .slice("#XSX#", "#CCC#", "#GGG#", "#CCC#", "#XXX#")
                    .where('S', controller(definition))
                    .where('X', blocks(CASING_HIGH_TEMPERATURE_SMELTING.get()).setMinGlobalLimited(30)
                            .and(autoAbilities(definition.getRecipeTypes()))
                            .and(Predicates.autoAbilities(true, false, false)))
                    .where('C', heatingCoils())
                    .where('M', abilities(PartAbility.MUFFLER))
                    .where('G', blocks(HEAT_VENT.get()))
                    .where('A', air())
                    .where('#', any())
                    .build())
            .workableCasingModel(GTCEu.id("block/casings/gcym/high_temperature_smelting_casing"),
                    GTCEu.id("block/multiblock/gcym/blast_alloy_smelter"))
            .additionalDisplay((controller, syncManager) -> {
                if (!(controller instanceof CoilWorkableElectricMultiblockMachine coilMachine))
                    return Collections.emptyList();
                BooleanSyncValue isFormed = syncManager.getOrCreateSyncHandler("isFormed", BooleanSyncValue.class,
                        () -> new BooleanSyncValue(controller::isFormed));
                IntSyncValue coilTemperature = syncManager.getOrCreateSyncHandler("coilTemperature", IntSyncValue.class,
                        () -> new IntSyncValue(() -> coilMachine.getCoilType().getCoilTemperature()));
                IntSyncValue machineTier = syncManager.getOrCreateSyncHandler("machineTier", IntSyncValue.class,
                        () -> new IntSyncValue(coilMachine::getTier));

                return Collections.singletonList(Text
                        .dynamic(() -> Component.translatable("gui.gtceu.machine.electric_blast_furnace.max_temp",
                                Component.literal(
                                        FormattingUtil.formatNumbers(coilTemperature.getIntValue() +
                                                100L * Math.max(0, machineTier.getIntValue() - GTValues.MV)) + "K")
                                        .setStyle(Style.EMPTY.withColor(ChatFormatting.RED))))
                        .asWidget().setEnabledIf(w -> isFormed.getBoolValue()));
            })
            .register();

    // spotless:off



    // spotless:on
}
