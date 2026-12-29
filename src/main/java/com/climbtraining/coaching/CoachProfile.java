package com.climbtraining.coaching;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/** Existence of a profile makes the user a coach (SPEC §4.1). */
@Entity
@Table(name = "coach_profile")
public class CoachProfile extends BaseEntity {

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	private User user;

	@Column(length = 2000)
	private String bio;

	@Column(name = "accepting_clients", nullable = false)
	private boolean acceptingClients = true;

	@ManyToMany
	@JoinTable(name = "coach_profile_speciality", joinColumns = @JoinColumn(name = "coach_profile_id"),
			inverseJoinColumns = @JoinColumn(name = "coach_speciality_id"))
	private Set<CoachSpeciality> specialities = new HashSet<>();

	@Version
	@Column(nullable = false)
	private int version;

	protected CoachProfile() {
	}

	public CoachProfile(User user) {
		this.user = user;
	}

	public void update(String bio, boolean acceptingClients, Collection<CoachSpeciality> specialities) {
		this.bio = bio;
		this.acceptingClients = acceptingClients;
		this.specialities.clear();
		this.specialities.addAll(specialities);
	}

	public User getUser() {
		return user;
	}

	public String getBio() {
		return bio;
	}

	public boolean isAcceptingClients() {
		return acceptingClients;
	}

	public Set<CoachSpeciality> getSpecialities() {
		return specialities;
	}

}
