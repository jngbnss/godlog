package dev.godlog.week;

public record GoalDto(Long id, Goal.Area area, Goal.Tier tier, String title, Goal.MetricType metricType,
		Integer weeklyTarget, boolean archived, int sortOrder, long version) {

	public static GoalDto of(Goal g) {
		return new GoalDto(g.getId(), g.getArea(), g.getTier(), g.getTitle(), g.getMetricType(), g.getWeeklyTarget(),
				g.isArchived(), g.getSortOrder(), g.getVersion());
	}
}
