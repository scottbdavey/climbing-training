package com.climbtraining.gym;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.reference.Equipment;
import com.climbtraining.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "gym_equipment")
public class GymEquipment extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "gym_id", nullable = false)
	private Gym gym;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "equipment_id", nullable = false, updatable = false)
	private Equipment equipment;

	@Column(length = 500)
	private String notes;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "added_by_user_id")
	private User addedBy;

	protected GymEquipment() {
	}

	GymEquipment(Gym gym, Equipment equipment, String notes, User addedBy) {
		this.gym = gym;
		this.equipment = equipment;
		this.notes = notes;
		this.addedBy = addedBy;
	}

	public Equipment getEquipment() {
		return equipment;
	}

	public String getNotes() {
		return notes;
	}

	void setNotes(String notes) {
		this.notes = notes;
	}

}
