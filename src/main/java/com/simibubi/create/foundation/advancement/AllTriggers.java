package com.simibubi.create.foundation.advancement;

import java.util.LinkedList;
import java.util.List;

import com.simibubi.create.Create;

import net.minecraft.advancements.triggers.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

public class AllTriggers {

	private static final List<CriterionTriggerBase<?>> triggers = new LinkedList<>();

	public static SimpleCreateTrigger addSimple(String id) {
		return add(new SimpleCreateTrigger(id));
	}

	private static <T extends CriterionTriggerBase<?>> T add(T instance) {
		triggers.add(instance);
		return instance;
	}

	public static void register(RegisterEvent event) {
		triggers.forEach(trigger -> event.register(Registries.TRIGGER_TYPE, trigger.getId(), () -> trigger));
	}

}
