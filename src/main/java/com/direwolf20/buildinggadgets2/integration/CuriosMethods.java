package com.direwolf20.buildinggadgets2.integration;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.ArrayList;

import static com.direwolf20.buildinggadgets2.util.BuildingUtils.*;

/// Helpers for pulling from and pushing into item/fluid storage held in Curios slots.
///
/// Capabilities are looked up with `itemInSlot.getCapability(cap, ItemAccess.forStack(itemInSlot))`
/// rather than `ItemAccess.forStack(stack).getCapability(cap)`. The latter hands the provider a copy
/// of the stack, which breaks mods that cache their handler per stack instance (Sophisticated
/// Backpacks is the main one, its menu goes stale).
///
/// After changing something we call `setStackInSlot` with the same stack. Curios doesn't notice
/// in-place component changes, so without this the client never gets the update.
///
/// Note: a `return` inside `getCurios().forEach` only moves on to the next slot type, it doesn't
/// leave the method. Each lambda checks up front whether there's anything left to do.
public class CuriosMethods {

    public static void removeFluidStacksFromInventory(Player player, FluidStack fluidStack, boolean simulate) {
        var curios = CuriosApi.getCuriosInventory(player);
        curios.ifPresent(handler -> handler.getCurios().forEach((id, stackHandler) -> {
            if (fluidStack.isEmpty()) return;
            for (int j = 0; j < stackHandler.getSlots(); j++) {
                ItemStack itemInSlot = stackHandler.getStacks().getStackInSlot(j);
                if (itemInSlot.isEmpty()) continue;
                int before = fluidStack.getAmount();
                ResourceHandler<ItemResource> nestedItemHandler = itemInSlot.getCapability(Capabilities.Item.ITEM, ItemAccess.forStack(itemInSlot));
                if (nestedItemHandler != null) {
                    checkItemHandlerForFluids(nestedItemHandler, fluidStack, simulate);
                }
                if (!fluidStack.isEmpty()) {
                    ResourceHandler<FluidResource> fluidCap = itemInSlot.getCapability(Capabilities.Fluid.ITEM, ItemAccess.forStack(itemInSlot));
                    if (fluidCap != null) drainFluidFromHandler(fluidCap, fluidStack, simulate);
                }
                if (!simulate && fluidStack.getAmount() != before)
                    stackHandler.getStacks().setStackInSlot(j, itemInSlot);
                if (fluidStack.isEmpty()) return;
            }
        }));
    }

    public static void removeStacksFromInventory(Player player, ArrayList<ItemStack> testArray, boolean simulate) {
        var curios = CuriosApi.getCuriosInventory(player);
        curios.ifPresent(handler -> handler.getCurios().forEach((id, stackHandler) -> {
            if (testArray.isEmpty()) return;
            for (int j = 0; j < stackHandler.getSlots(); j++) {
                ItemStack itemInSlot = stackHandler.getStacks().getStackInSlot(j);
                if (itemInSlot.isEmpty()) continue;
                ResourceHandler<ItemResource> nestedHandler = itemInSlot.getCapability(Capabilities.Item.ITEM, ItemAccess.forStack(itemInSlot));
                if (nestedHandler != null) {
                    int before = testArray.size();
                    checkHandlerForItems(nestedHandler, testArray, simulate);
                    if (!simulate && testArray.size() != before)
                        stackHandler.getStacks().setStackInSlot(j, itemInSlot);
                    if (testArray.isEmpty()) return;
                }
            }
        }));
    }

    public static void countItemStacks(Player player, ItemStack itemStack, int[] counter) {
        var curiosOpt = CuriosApi.getCuriosInventory(player);
        curiosOpt.ifPresent(handler -> handler.getCurios().forEach((id, stackHandler) -> {
            for (int i = 0; i < stackHandler.getSlots(); i++) {
                ItemStack itemInSlot = stackHandler.getStacks().getStackInSlot(i);
                if (itemInSlot.isEmpty()) continue;
                ResourceHandler<ItemResource> nestedHandler = itemInSlot.getCapability(Capabilities.Item.ITEM, ItemAccess.forStack(itemInSlot));
                if (nestedHandler == null) continue;
                int size = nestedHandler.size();
                for (int j = 0; j < size; j++) {
                    ItemResource nestedResource = nestedHandler.getResource(j);
                    if (nestedResource.isEmpty()) continue;
                    if (ItemStack.isSameItem(nestedResource.toStack(), itemStack))
                        counter[0] += nestedHandler.getAmountAsInt(j);
                }
            }
        }));
    }

    public static void giveFluidToPlayer(Player player, FluidStack returnedFluid) {
        var curios = CuriosApi.getCuriosInventory(player);
        curios.ifPresent(handler -> handler.getCurios().forEach((id, stackHandler) -> {
            if (returnedFluid.isEmpty()) return;
            for (int i = 0; i < stackHandler.getSlots(); i++) {
                ItemStack itemInSlot = stackHandler.getStacks().getStackInSlot(i);
                if (itemInSlot.isEmpty()) continue;
                int before = returnedFluid.getAmount();
                ResourceHandler<ItemResource> nestedItemHandler = itemInSlot.getCapability(Capabilities.Item.ITEM, ItemAccess.forStack(itemInSlot));
                if (nestedItemHandler != null) {
                    insertFluidIntoItemHandler(nestedItemHandler, returnedFluid, false);
                }
                if (!returnedFluid.isEmpty()) {
                    ResourceHandler<FluidResource> fluidCap = itemInSlot.getCapability(Capabilities.Fluid.ITEM, ItemAccess.forStack(itemInSlot));
                    if (fluidCap != null) insertFluidIntoHandler(fluidCap, returnedFluid, false);
                }
                if (returnedFluid.getAmount() != before)
                    stackHandler.getStacks().setStackInSlot(i, itemInSlot);
                if (returnedFluid.isEmpty()) return;
            }
        }));
    }

    public static void giveItemToPlayer(Player player, ItemStack realReturnedItem) {
        var curiosOpt = CuriosApi.getCuriosInventory(player);
        curiosOpt.ifPresent(handler -> handler.getCurios().forEach((id, stackHandler) -> {
            if (realReturnedItem.isEmpty()) return;
            for (int i = 0; i < stackHandler.getSlots(); i++) {
                ItemStack itemInSlot = stackHandler.getStacks().getStackInSlot(i);
                if (itemInSlot.isEmpty()) continue;
                ResourceHandler<ItemResource> nestedHandler = itemInSlot.getCapability(Capabilities.Item.ITEM, ItemAccess.forStack(itemInSlot));
                if (nestedHandler == null) continue;
                int inserted = ResourceHandlerUtil.insertStacking(nestedHandler, ItemResource.of(realReturnedItem), realReturnedItem.getCount(), null);
                if (inserted > 0) {
                    realReturnedItem.shrink(inserted);
                    stackHandler.getStacks().setStackInSlot(i, itemInSlot);
                }
                if (realReturnedItem.isEmpty()) return;
            }
        }));
    }
}
