package com.climbtraining.gym;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.reference.Equipment;
import com.climbtraining.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** A user-contributed gym (SPEC §4.9). A merged gym points at the gym that replaced it. */
@Entity
@Table(name = "gym")
public class Gym extends BaseEntity {

	@Column(nullable = false, length = 200)
	private String name;

	@Column(nullable = false, length = 100)
	private String city;

	@Column(nullable = false, length = 100)
	private String country;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "created_by_user_id", updatable = false)
	private User createdBy;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "merged_into_gym_id")
	private Gym mergedInto;

	@OneToMany(mappedBy = "gym", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<GymEquipment> equipment = new ArrayList<>();

	@OneToMany(mappedBy = "gym", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("sortOrder")
	private List<GymCircuitGrade> circuitGrades = new ArrayList<>();

	@Version
	@Column(nullable = false)
	private int version;

	protected Gym() {
	}

	Gym(String name, String city, String country, User createdBy) {
		this.name = name;
		this.city = city;
		this.country = country;
		this.createdBy = createdBy;
	}

	/** Follows merges to the gym that is current now. */
	public Gym current() {
		Gym gym = this;
		while (gym.mergedInto != null) {
			gym = gym.mergedInto;
		}
		return gym;
	}

	public boolean isMerged() {
		return mergedInto != null;
	}

	Optional<GymEquipment> findEquipment(String code) {
		return equipment.stream().filter(e -> e.getEquipment().getCode().equals(code)).findFirst();
	}

	GymEquipment addEquipment(Equipment item, String notes, User addedBy) {
		GymEquipment added = new GymEquipment(this, item, notes, addedBy);
		equipment.add(added);
		return added;
	}

	void removeEquipment(GymEquipment item) {
		equipment.remove(item);
	}

	/** Replaces the circuit, keeping the given order. */
	void replaceCircuit(List<GymCircuitGrade.Spec> specs) {
		circuitGrades.clear();
		int order = 1;
		for (GymCircuitGrade.Spec spec : specs) {
			circuitGrades.add(new GymCircuitGrade(this, spec, order++));
		}
	}

	void mergeInto(Gym target) {
		this.mergedInto = target;
	}

	public boolean sameAs(Gym other) {
		return other != null && Objects.equals(getId(), other.getId());
	}

	public String getName() {
		return name;
	}

	void setName(String name) {
		this.name = name;
	}

	public String getCity() {
		return city;
	}

	void setCity(String city) {
		this.city = city;
	}

	public String getCountry() {
		return country;
	}

	void setCountry(String country) {
		this.country = country;
	}

	public User getCreatedBy() {
		return createdBy;
	}

	public Gym getMergedInto() {
		return mergedInto;
	}

	public List<GymEquipment> getEquipment() {
		return equipment;
	}

	public List<GymCircuitGrade> getCircuitGrades() {
		return circuitGrades;
	}

}
