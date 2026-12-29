package com.climbtraining.gym;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.reference.Equipment;
import com.climbtraining.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Equipment the user owns, at home or portable (SPEC §4.9). */
@Entity
@Table(name = "user_equipment")
public class UserEquipment extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	private User user;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "equipment_id", nullable = false, updatable = false)
	private Equipment equipment;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 8, updatable = false)
	private EquipmentLocation location;

	@Column(length = 500)
	private String notes;

	protected UserEquipment() {
	}

	UserEquipment(User user, Equipment equipment, EquipmentLocation location, String notes) {
		this.user = user;
		this.equipment = equipment;
		this.location = location;
		this.notes = notes;
	}

	public User getUser() {
		return user;
	}

	public Equipment getEquipment() {
		return equipment;
	}

	public EquipmentLocation getLocation() {
		return location;
	}

	public String getNotes() {
		return notes;
	}

}
