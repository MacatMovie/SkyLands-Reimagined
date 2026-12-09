package net.deepcanion.skylands.procedures;

import net.deepcanion.skylands.worldgen.VerticalLayout;
public class HappySlobertNaturalEntitySpawningConditionProcedure {
	public static boolean execute(double y) {
		return y > VerticalLayout.at(200);
	}
}
