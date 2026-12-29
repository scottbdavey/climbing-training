package com.climbtraining.exercise;

import com.climbtraining.reference.Equipment;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/** Equipment in the same group are alternatives (OR); every group must be satisfied (AND). */
@Embeddable
public class EquipmentRequirement {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "equipment_id", nullable = false)
	private Equipment equipment;

	@Column(name = "requirement_group", nullable = false)
	private short group;

	protected EquipmentRequirement() {
	}

	public EquipmentRequirement(Equipment equipment, int group) {
		this.equipment = equipment;
		this.group = (short) group;
	}

	public Equipment getEquipment() {
		return equipment;
	}

	public int getGroup() {
		return group;
	}

}
