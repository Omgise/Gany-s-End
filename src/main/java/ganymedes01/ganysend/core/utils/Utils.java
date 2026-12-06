package ganymedes01.ganysend.core.utils;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import ganymedes01.ganysend.lib.Reference;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.oredict.OreDictionary;

/**
 * Gany's End
 *
 * @author ganymedes01
 *
 */

public class Utils {

	public static String getUnlocalisedName(String name) {
		return Reference.MOD_ID + "." + name;
	}

	public static String getBlockTexture(String name) {
		return Reference.ITEM_BLOCK_TEXTURE_PATH + name;
	}

	public static String getItemTexture(String name) {
		return Reference.ITEM_BLOCK_TEXTURE_PATH + name;
	}

	public static String getArmourTexture(String name, int layer) {
		return Reference.ARMOUR_TEXTURE_PATH + name.toLowerCase() + "_layer_" + layer + ".png";
	}

	public static String getGUITexture(String name) {
		return Reference.GUI_TEXTURE_PATH + name + ".png";
	}

	public static String getEntityTexture(String name) {
		return Reference.ENTITY_TEXTURE_PATH + name + ".png";
	}

	public static String getConainerName(String name) {
		return "container." + Reference.MOD_ID + "." + name;
	}

	public static int getColour(int R, int G, int B) {
		return new Color(R < 0 ? 0 : R, G < 0 ? 0 : G, B < 0 ? 0 : B).getRGB() & 0x00ffffff;
	}

	public static ResourceLocation getResource(String path) {
		return new ResourceLocation(path);
	}

	public static ArrayList<Integer> getRandomizedList(int min, int max) {
		ArrayList<Integer> list = new ArrayList<Integer>();
		for (int i = min; i < max; i++)
			list.add(i);
		Collections.shuffle(list);
		return list;
	}

	public static EntityPlayer getPlayer(World world) {
		if (world.isRemote || !(world instanceof WorldServer))
			return null;
		return FakePlayerFactory.get((WorldServer) world, new GameProfile(UUID.nameUUIDFromBytes(Reference.MOD_ID.getBytes()), "[" + Reference.CHANNEL + "]"));
	}

	@SuppressWarnings("unchecked")
	public static <T> T getTileEntity(IBlockAccess world, int x, int y, int z, Class<T> cls) {
		// world is null while a client packet arrives before the world exists (disconnect race).
		TileEntity tile = world == null ? null : world.getTileEntity(x, y, z);
		if (!cls.isInstance(tile))
			return null;
		return (T) tile;
	}

	/**
	 * Reads the {Position:[x,y,z], Dimension:d} tag written by the Ender Tag and the bound Endium tools.
	 * Hand-edited or partially written NBT can carry a missing or short array; every caller used to index
	 * the array directly, which is an AIOOBE as soon as a player forges such a tag (NEI, commands, crafting
	 * tools) or an old item loses part of its data. Returns null when the tag is unusable.
	 */
	public static int[] getTaggedPosition(NBTTagCompound nbt) {
		if (nbt == null || !nbt.hasKey("Position") || !nbt.hasKey("Dimension"))
			return null;
		int[] pos = nbt.getIntArray("Position");
		return pos != null && pos.length >= 3 ? pos : null;
	}

	public static boolean isStackOre(ItemStack stack, String oreName) {
		if (stack == null)
			return false;
		int ore = OreDictionary.getOreID(oreName);
		for (int id : OreDictionary.getOreIDs(stack))
			if (id == ore)
				return true;
		return false;
	}
}