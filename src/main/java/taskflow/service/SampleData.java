package taskflow.service;

import taskflow.model.Category;
import taskflow.model.Priority;
import taskflow.model.Recurrence;
import taskflow.model.Status;
import taskflow.model.SubTask;
import taskflow.model.Task;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Builds a realistic set of student tasks so the application can be demonstrated instantly. */
public final class SampleData {

    private SampleData() { }

    public static List<Task> create() {
        LocalDate today = LocalDate.now();
        List<Task> list = new ArrayList<>();

        Task report = make("Write OOP with Java AAT-2 report", Category.STUDY, Priority.CRITICAL, today.plusDays(1), LocalTime.of(17, 0));
        report.setStatus(Status.IN_PROGRESS);
        report.setNotes("Follow the department template. Add screenshots, class diagram and testing table.");
        SubTask code = new SubTask("Finish JavaFX application", true);
        code.addChild(new SubTask("Model and exceptions", true));
        code.addChild(new SubTask("JDBC repository", true));
        code.addChild(new SubTask("User interface", false));
        report.getSubTasks().add(code);
        report.getSubTasks().add(new SubTask("Capture screenshots", false));
        SubTask rep = new SubTask("Write report sections", false);
        rep.addChild(new SubTask("Design and architecture", true));
        rep.addChild(new SubTask("Testing plan", false));
        report.getSubTasks().add(rep);
        report.getTags().add("aat");
        report.addFocusMinutes(75);
        list.add(report);

        list.add(make("Revise DBMS normalization", Category.STUDY, Priority.HIGH, today, LocalTime.of(20, 0)));
        list.add(make("Pay hostel fees", Category.FINANCE, Priority.CRITICAL, today.minusDays(2), null));
        list.add(make("Submit lab record for Data Structures", Category.WORK, Priority.HIGH, today.minusDays(1), LocalTime.of(10, 30)));
        list.add(make("Buy lab observation notebooks", Category.SHOPPING, Priority.LOW, today.plusDays(3), null));
        list.add(make("Book dentist appointment", Category.HEALTH, Priority.MEDIUM, today.plusDays(5), null));
        list.add(make("Plan club event schedule", Category.WORK, Priority.MEDIUM, today.plusDays(6), LocalTime.of(16, 0)));
        list.add(make("Call grandparents", Category.PERSONAL, Priority.LOW, today.plusDays(2), LocalTime.of(19, 30)));
        Task idea = make("Learn Git branching", Category.STUDY, Priority.MEDIUM, null, null);
        idea.getTags().add("skills");
        list.add(idea);
        list.add(make("Read research paper on JavaFX performance", Category.OTHER, Priority.LOW, null, null));

        Task gym = Task.restore(0, "Morning workout", "30 minutes cardio", Category.HEALTH, Priority.MEDIUM,
                Status.PENDING, today, LocalTime.of(6, 30), Recurrence.DAILY, LocalDateTime.now().minusDays(9));
        list.add(gym);
        Task review = Task.restore(0, "Weekly planning review", "", Category.PERSONAL, Priority.HIGH,
                Status.PENDING, today.plusDays(4), LocalTime.of(18, 0), Recurrence.WEEKLY, LocalDateTime.now().minusDays(9));
        list.add(review);

        // completed tasks spread over the last days feed the charts and the streak
        String[] done = {"Complete Java Module 1 notes", "Solve 10 aptitude questions", "Finish Maths assignment",
                "Clean the desk", "Push project to GitHub", "Prepare presentation slides", "Revise OOP concepts",
                "Submit physics record", "Reply to mentor email"};
        Category[] cats = {Category.STUDY, Category.STUDY, Category.STUDY, Category.PERSONAL, Category.WORK,
                Category.WORK, Category.STUDY, Category.STUDY, Category.WORK};
        int[] daysAgo = {0, 0, 1, 1, 2, 3, 3, 5, 6};
        for (int i = 0; i < done.length; i++) {
            Task t = make(done[i], cats[i], i % 3 == 0 ? Priority.HIGH : Priority.MEDIUM, today.minusDays(daysAgo[i]), null);
            t.markComplete();
            t.setCompletedAt(LocalDateTime.now().minusDays(daysAgo[i]).withHour(9 + i % 8));
            list.add(t);
        }
        return list;
    }

    private static Task make(String title, Category c, Priority p, LocalDate due, LocalTime time) {
        Task t = new Task(title, c, p, due);
        t.setDueTime(time);
        return t;
    }
}
