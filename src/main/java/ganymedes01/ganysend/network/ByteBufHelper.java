package ganymedes01.ganysend.network;

import cpw.mods.fml.common.network.ByteBufUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

/**
 * Gany's End
 *
 * @author ganymedes01
 *
 */

public class ByteBufHelper {

	public static void writeFluidStack(FluidStack fluid, ByteBuf buffer) {
		if (fluid == null)
			buffer.writeInt(-1);
		else {
			buffer.writeInt(fluid.getFluidID());
			buffer.writeInt(fluid.amount);
			ByteBufUtils.writeTag(buffer, fluid.tag);
		}
	}

	public static FluidStack readFluidStack(ByteBuf buffer) {
		int fluidID = buffer.readInt();
		if (fluidID <= -1)
			return null;

		// Always consume the payload: an old save can reference a fluid whose mod is no longer installed,
		// and FluidRegistry#getFluid then returns null. Building a FluidStack around it would NPE later in
		// the renderer (fluid.getFluid().getStillIcon()) and in the neighbour fill loop.
		int amount = buffer.readInt();
		NBTTagCompound tag = ByteBufUtils.readTag(buffer);
		Fluid fluid = FluidRegistry.getFluid(fluidID);
		return fluid == null ? null : new FluidStack(fluid, amount, tag);
	}
}