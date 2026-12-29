package com.climbtraining.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.climbtraining.actual.ActualService;
import com.climbtraining.actual.ClimbingService;
import com.climbtraining.auth.AuthService;
import com.climbtraining.climbing.ClimbService;
import com.climbtraining.coaching.ClientService;
import com.climbtraining.coaching.CoachProfileService;
import com.climbtraining.coaching.CoachingService;
import com.climbtraining.exercise.ExerciseService;
import com.climbtraining.goal.GoalService;
import com.climbtraining.gym.GymService;
import com.climbtraining.gym.MyGymService;
import com.climbtraining.injury.InjuryService;
import com.climbtraining.notification.NotificationService;
import com.climbtraining.goal.TrainingEventService;
import com.climbtraining.performance.PerformanceTestService;
import com.climbtraining.plan.PlanService;
import com.climbtraining.plan.ScheduleService;
import com.climbtraining.plan.SessionService;
import com.climbtraining.recommendation.SubstitutionService;
import com.climbtraining.reference.ReferenceDataService;
import com.climbtraining.user.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest
@Import(SecurityConfig.class)
class SecurityConfigTests {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private AuthService authService;

	@MockitoBean
	private UserService userService;

	@MockitoBean
	private CoachProfileService coachProfileService;

	@MockitoBean
	private CoachingService coachingService;

	@MockitoBean
	private ClientService clientService;

	@MockitoBean
	private GoalService goalService;

	@MockitoBean
	private TrainingEventService trainingEventService;

	@MockitoBean
	private ReferenceDataService referenceDataService;

	@MockitoBean
	private ExerciseService exerciseService;

	@MockitoBean
	private PlanService planService;

	@MockitoBean
	private SessionService sessionService;

	@MockitoBean
	private ScheduleService scheduleService;

	@MockitoBean
	private ActualService actualService;

	@MockitoBean
	private NotificationService notificationService;

	@MockitoBean
	private ClimbService climbService;

	@MockitoBean
	private ClimbingService climbingService;

	@MockitoBean
	private InjuryService injuryService;

	@MockitoBean
	private GymService gymService;

	@MockitoBean
	private MyGymService myGymService;

	@MockitoBean
	private SubstitutionService substitutionService;

	@MockitoBean
	private PerformanceTestService performanceTestService;

	@Test
	void apiRequiresAuthentication() throws Exception {
		mockMvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
	}

	@Test
	void invalidBearerTokenIsRejected() throws Exception {
		mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer not-a-jwt"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void publicAuthEndpointsDoNotRequireAuthentication() throws Exception {
		mockMvc.perform(post("/api/v1/auth/password-reset/request").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"sam@example.com\"}"))
			.andExpect(result -> assertThat(result.getResponse().getStatus()).isNotEqualTo(401));
	}

	@Test
	void coachingEndpointsRequireAuthentication() throws Exception {
		mockMvc.perform(get("/api/v1/coach-specialities")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/clients/1")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/me/goals")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/grade-systems")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/exercises")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/plans/1")).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/v1/invites/redeem").contentType(MediaType.APPLICATION_JSON)
			.content("{\"code\":\"abc\"}")).andExpect(status().isUnauthorized());
	}

	@Test
	void resendVerificationRequiresAuthentication() throws Exception {
		mockMvc.perform(post("/api/v1/auth/resend-verification")).andExpect(status().isUnauthorized());
	}

}
