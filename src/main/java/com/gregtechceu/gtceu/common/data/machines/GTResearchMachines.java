package com.gregtechceu.gtceu.common.data.machines;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MachineInstanceFactory;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.registry.registrate.builder.MachineBuilder;
import com.gregtechceu.gtceu.api.registry.registrate.entry.MachineEntry;
import com.gregtechceu.gtceu.client.util.TooltipHelper;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DataAccessHatchMachine;
import com.gregtechceu.gtceu.utils.lang.GTCommonComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;

import javax.annotation.ParametersAreNonnullByDefault;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties.IS_FORMED;
import static com.gregtechceu.gtceu.api.multiblock.Predicates.*;
import static com.gregtechceu.gtceu.api.multiblock.util.RelativeDirection.*;
import static com.gregtechceu.gtceu.common.data.GTBlocks.*;
import static com.gregtechceu.gtceu.common.data.models.GTMachineModels.*;
import static com.gregtechceu.gtceu.common.registry.GTRegistration.REGISTRATE;

@SuppressWarnings("unused")
@MethodsReturnNonnullByDefault
@ParametersAreNonnullByDefault
public class GTResearchMachines {

    ////////////////////////////////////////////
    // ******** MULTIBLOCK PARTS ********//
    ////////////////////////////////////////////

    public static final MachineEntry<MachineDefinition> BASIC_DATA_ACCESS_HATCH = REGISTRATE
            .machine("basic_data_access_hatch", (holder) -> new DataAccessHatchMachine(holder, HV, false))
            .lang("Basic Data Access Hatch")
            .tier(HV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.DATA_ACCESS)
            .tooltips(Component.translatable("machine.gtceu.data_access_hatch.tooltip.0"),
                    Component.translatable("machine.gtceu.data_access_hatch.tooltip.1",
                            GTCommonComponents.formattedNumber(4).withStyle(ChatFormatting.WHITE)),
                    GTCommonComponents.PART_SHARING_DISABLED)
            .overlayTieredHullModel("data_access_hatch")
            .register();

    public static final MachineEntry<MachineDefinition> DATA_ACCESS_HATCH = REGISTRATE
            .machine("data_access_hatch", (holder) -> new DataAccessHatchMachine(holder, EV, false))
            .lang("Data Access Hatch")
            .tier(EV)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.DATA_ACCESS)
            .tooltips(Component.translatable("machine.gtceu.data_access_hatch.tooltip.0"),
                    GTCommonComponents.formattedNumber(9).withStyle(ChatFormatting.WHITE),
                    GTCommonComponents.PART_SHARING_DISABLED)
            .overlayTieredHullModel("data_access_hatch")
            .register();

    public static final MachineEntry<MachineDefinition> CREATIVE_DATA_ACCESS_HATCH = REGISTRATE
            .machine("creative_data_access_hatch", (holder) -> new DataAccessHatchMachine(holder, MAX, true))
            .lang("Creative Data Access Hatch")
            .tier(MAX)
            .rotationState(RotationState.ALL)
            .abilities(PartAbility.DATA_ACCESS)
            .modelProperty(IS_FORMED, false)
            .tooltips(Component.translatable("machine.gtceu.data_access_hatch.tooltip.0"),
                    GTCommonComponents.CREATIVE_NEEDED,
                    GTCommonComponents.PART_SHARING_DISABLED)
            .overlayTieredHullModel("data_access_hatch_creative")
            .register();

    //////////////////////////////////////
    // *********** HPCA ***********//
    //////////////////////////////////////

    public static final Component OVERHEAT_TOOLTIP = Component
            .translatable("machine.gtceu.hpca_component.tooltip.damaged")
            .withStyle(style -> style.withColor(TooltipHelper.BLINKING_ORANGE.getCurrent()));

    private static <
            MACHINE extends MetaMachine> MachineBuilder<MachineDefinition, MACHINE, ?> registerDataHatch(String name,
                                                                                                         String displayName,
                                                                                                         int tier,
                                                                                                         MachineInstanceFactory<MACHINE> constructor,
                                                                                                         String model,
                                                                                                         PartAbility... abilities) {
        return REGISTRATE.machine(name, constructor)
                .lang(displayName)
                .tier(tier)
                .rotationState(RotationState.ALL)
                .abilities(abilities)
                .overlayTieredHullModel(model);
    }

    private static <
            MACHINE extends MetaMachine> MachineBuilder<MachineDefinition, MACHINE, ?> registerHPCAPart(String name,
                                                                                                        String displayName,
                                                                                                        MachineInstanceFactory<MACHINE> constructor,
                                                                                                        String texture,
                                                                                                        boolean isAdvanced) {
        return REGISTRATE.machine(name, constructor)
                .lang(displayName)
                .rotationState(RotationState.ALL)
                .abilities(PartAbility.HPCA_COMPONENT)
                .modelProperty(GTMachineModelProperties.IS_FORMED, false)
                .modelProperty(GTMachineModelProperties.IS_HPCA_PART_DAMAGED, false)
                .modelProperty(GTMachineModelProperties.IS_ACTIVE, false)
                .model(createHPCAPartModel(isAdvanced,
                        GTCEu.id("block/overlay/machine/hpca/" + texture),
                        GTCEu.id("block/overlay/machine/hpca/damaged" + (isAdvanced ? "_advanced" : ""))));
    }

    public static void init() {}
}
