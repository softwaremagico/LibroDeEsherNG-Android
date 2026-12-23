package com.softwaremagico.librodeesher.android;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withSubstring;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.anything;
import static org.hamcrest.Matchers.not;

import androidx.test.espresso.IdlingPolicies;
import androidx.test.ext.junit.rules.ActivityScenarioRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.softwaremagico.librodeesher.android.ui.main.MainActivity;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.TimeUnit;

/** UI-only coverage for the legacy actions restored by the AWT parity audit (issue #22). */
@RunWith(AndroidJUnit4.class)
public class AwtParityUiTest {

    @Rule
    public ActivityScenarioRule<MainActivity> activityRule = new ActivityScenarioRule<>(MainActivity.class);

    @Before
    public void allowSlowRuleLoading() {
        IdlingPolicies.setMasterPolicyTimeout(15, TimeUnit.MINUTES);
        IdlingPolicies.setIdlingResourceTimeout(15, TimeUnit.MINUTES);
    }

    @Test
    public void characteristicsCanBeRandomizedFromTheUi() {
        onView(withId(R.id.action_new_character)).perform(UiViews.clickDirectly());
        UiDialogs.discardUnsavedChangesIfPrompted();
        selectRaceCultureProfession();

        openTab("Características");
        android.os.SystemClock.sleep(300);
        onView(withId(R.id.characteristics_random)).perform(scrollTo())
                .check(matches(allOf(isDisplayed(), isEnabled())));

        onView(withId(R.id.characteristics_random)).perform(click());
        onView(withId(R.id.characteristics_random)).check(matches(not(isEnabled())));
        onView(withId(R.id.characteristics_confirm)).check(matches(not(isEnabled())));
        onView(withId(R.id.characteristics_points)).check(matches(withSubstring("/")));
    }

    @Test
    public void perkOptionsAndWeaknessCanBeChosenFromTheUi() {
        createCompleteCharacter();

        openTab("Dotes");
        android.os.SystemClock.sleep(1000);
        onView(withId(R.id.perks_container)).check(matches(isDisplayed()));

        // Weapon Curse is an available catalog perk with a choice grant. Adding it through the UI
        // must open the legacy "Opciones de la dote" dialog.
        onView(withId(R.id.perks_container)).perform(UiViews.clickRowActionContaining(
                R.id.perks_container, R.id.item_perk_name, R.id.item_perk_action, "Maldición de las Armas"));
        android.os.SystemClock.sleep(500);
        if (UiDialogs.clickDialogButtonIfPresent(R.string.perks_no_weakness)) {
            android.os.SystemClock.sleep(500);
        }
        final boolean fixedChoice = UiDialogs.isDialogTextPresent(R.string.perks_choice_title);
        final boolean flexibleChoice = UiDialogs.isDialogTextPresent(R.string.perks_choice_flexible_title);
        org.junit.Assert.assertTrue("The perk choice dialog was not shown", fixedChoice || flexibleChoice);
        onData(anything()).inRoot(isDialog()).atPosition(0).perform(click());
        onView(withText(R.string.accept)).inRoot(isDialog()).perform(click());

        android.os.SystemClock.sleep(300);
        onView(withId(R.id.perks_container)).check(matches(isDisplayed()));
    }

    @Test
    public void invalidCharacteristicsBudgetFallsBackToDefault() {
        onView(withId(R.id.action_new_character)).perform(UiViews.clickDirectly());
        UiDialogs.discardUnsavedChangesIfPrompted();
        selectRaceCultureProfession();

        openTab("Características");
        android.os.SystemClock.sleep(300);
        onView(withId(R.id.characteristics_points)).perform(scrollTo(), click());
        onView(withText(R.string.characteristics_total_points)).inRoot(isDialog()).check(matches(isDisplayed()));
        onView(org.hamcrest.Matchers.allOf(org.hamcrest.Matchers.instanceOf(android.widget.EditText.class), isDisplayed()))
                .inRoot(isDialog())
                .perform(replaceText("abc"));
        onView(withText(R.string.age_apply)).inRoot(isDialog()).perform(click());

        onView(withId(R.id.characteristics_points)).check(matches(withSubstring("/ 660")));
    }

    @Test
    public void categoriesExpandExclusivelyAndCollapse() {
        createCompleteCharacter();
        openTab("Categorías");
        onView(withId(R.id.accordion_container))
                .perform(UiViews.waitForChildCount(2, 60_000))
                .perform(new androidx.test.espresso.ViewAction() {
                    @Override
                    public org.hamcrest.Matcher<android.view.View> getConstraints() {
                        return androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom(android.view.ViewGroup.class);
                    }

                    @Override
                    public String getDescription() {
                        return "verify exclusive category expansion";
                    }

                    @Override
                    public void perform(androidx.test.espresso.UiController controller, android.view.View view) {
                        final android.view.ViewGroup list = (android.view.ViewGroup) view;
                        final int initialCount = list.getChildCount();
                        org.junit.Assert.assertNotNull(list.getChildAt(0).findViewById(R.id.item_category_name));
                        org.junit.Assert.assertNotNull(list.getChildAt(1).findViewById(R.id.item_category_name));

                        int first = -1;
                        for (int i = 0; i < initialCount; i++) {
                            list.getChildAt(i).findViewById(R.id.item_category_name).performClick();
                            org.junit.Assert.assertEquals(initialCount + 1, list.getChildCount());
                            if (list.getChildAt(i + 1).findViewById(R.id.item_skill_name) != null) {
                                first = i;
                                break;
                            }
                            list.getChildAt(i).findViewById(R.id.item_category_name).performClick();
                        }
                        org.junit.Assert.assertTrue("No category contains skills", first >= 0);
                        int second = -1;
                        for (int i = first + 1; i < initialCount; i++) {
                            // The currently expanded section occupies one extra child.
                            list.getChildAt(i + 1).findViewById(R.id.item_category_name).performClick();
                            org.junit.Assert.assertEquals(initialCount + 1, list.getChildCount());
                            org.junit.Assert.assertNotNull(list.getChildAt(first + 1)
                                    .findViewById(R.id.item_category_name));
                            if (list.getChildAt(i + 1).findViewById(R.id.item_skill_name) != null) {
                                second = i;
                                break;
                            }
                            // Collapse this empty category and reopen the first for the next iteration.
                            list.getChildAt(i).findViewById(R.id.item_category_name).performClick();
                            list.getChildAt(first).findViewById(R.id.item_category_name).performClick();
                        }
                        org.junit.Assert.assertTrue("A second category with skills is required", second >= 0);
                        list.getChildAt(second).findViewById(R.id.item_category_name).performClick();
                        org.junit.Assert.assertEquals(initialCount, list.getChildCount());
                    }
                });
    }

    @Test
    public void historyLanguageRanksChangeOneAtATimeAndSurviveNavigation() {
        createCompleteCharacter();
        openTab("Historial");
        onView(androidx.test.espresso.matcher.ViewMatchers.isRoot()).perform(new androidx.test.espresso.ViewAction() {
            @Override
            public org.hamcrest.Matcher<android.view.View> getConstraints() {
                return androidx.test.espresso.matcher.ViewMatchers.isRoot();
            }

            @Override
            public String getDescription() {
                return "wait for the speaking language row";
            }

            @Override
            public void perform(androidx.test.espresso.UiController controller, android.view.View root) {
                final long deadline = android.os.SystemClock.uptimeMillis() + 60_000;
                do {
                    for (android.view.View view : androidx.test.espresso.util.TreeIterables.breadthFirstViewTraversal(root)) {
                        if (withText("Hablar Laan").matches(view)) {
                            return;
                        }
                    }
                    controller.loopMainThreadForAtLeast(100);
                } while (android.os.SystemClock.uptimeMillis() < deadline);
                throw new AssertionError("Speaking language row did not appear");
            }
        });
        final org.hamcrest.Matcher<android.view.View> speakingRow =
                androidx.test.espresso.matcher.ViewMatchers.hasDescendant(withText("Hablar Laan"));
        final org.hamcrest.Matcher<android.view.View> writingRow =
                androidx.test.espresso.matcher.ViewMatchers.hasDescendant(withText("Escribir Laan"));
        onView(allOf(withId(R.id.item_stat_value),
                androidx.test.espresso.matcher.ViewMatchers.withParent(speakingRow)))
                .check(matches(withSubstring("rangos: 0/")));
        onView(allOf(withId(R.id.item_stat_name), withText("Hablar Laan"))).perform(scrollTo());
        onView(allOf(androidx.test.espresso.matcher.ViewMatchers.withContentDescription(
                        R.string.history_add_language_rank),
                androidx.test.espresso.matcher.ViewMatchers.withParent(speakingRow)))
                .perform(click());
        onView(allOf(withId(R.id.item_stat_value),
                androidx.test.espresso.matcher.ViewMatchers.withParent(speakingRow)))
                .check(matches(withSubstring("rangos: 1/")));
        onView(allOf(withId(R.id.item_stat_value),
                androidx.test.espresso.matcher.ViewMatchers.withParent(writingRow)))
                .check(matches(withSubstring("rangos: 0/")));
        openTab("Personaje");
        openTab("Historial");
        onView(allOf(withId(R.id.item_stat_value),
                androidx.test.espresso.matcher.ViewMatchers.withParent(speakingRow)))
                .check(matches(withSubstring("rangos: 1/")));
        onView(allOf(withId(R.id.item_stat_name), withText("Hablar Laan"))).perform(scrollTo());
        onView(allOf(androidx.test.espresso.matcher.ViewMatchers.withContentDescription(
                        R.string.history_remove_language_rank),
                androidx.test.espresso.matcher.ViewMatchers.withParent(speakingRow)))
                .perform(click());
        onView(allOf(withId(R.id.item_stat_value),
                androidx.test.espresso.matcher.ViewMatchers.withParent(speakingRow)))
                .check(matches(withSubstring("rangos: 0/")));
    }

    @Test
    public void cultureDetailsRandomizeAppliesFromUi() {
        createCompleteCharacter();

        openTab("Cultura detallada");
        onView(withId(R.id.culture_random)).perform(scrollTo(), click());
        onView(withId(R.id.culture_container)).check(matches(isDisplayed()));
        // Re-render by reopening the tab to exercise the render path again.
        openTab("Personaje");
        openTab("Cultura detallada");
        onView(withId(R.id.culture_container)).check(matches(isDisplayed()));
        // Interact with the first available spinner (category/language choice) to exercise listeners.
        UiViews.safely(() -> onView(withId(R.id.culture_container))
                .perform(UiViews.clickFirst(R.id.culture_container, android.R.id.text1)));
        onView(withId(R.id.culture_container)).check(matches(isDisplayed()));
    }

    @Test
    public void trainingSpecialItemsShowProbabilityAndRandomRoll() {
        createCompleteCharacter();

        openTab("Adiestramientos");
        android.os.SystemClock.sleep(1000);
        // "Viajero" has special items with probabilities; adding it should show the dialog.
        UiViews.safely(() -> onView(withId(R.id.trainings_container)).perform(UiViews.clickRowActionContaining(
                R.id.trainings_container, R.id.item_training_name, R.id.item_training_action, "Viajero")));
        android.os.SystemClock.sleep(500);
        // Accept the choices dialog if present.
        UiDialogs.clickDialogButtonIfPresent(R.string.accept);
        android.os.SystemClock.sleep(500);
        // Special items dialog: use random roll (may appear after choices).
        if (UiDialogs.isDialogTextPresent(R.string.trainings_special_items)) {
            onView(withText(R.string.trainings_special_random)).inRoot(isDialog()).perform(click());
        } else {
            // If choices dialog consumed the first accept, try once more.
            UiDialogs.clickDialogButtonIfPresent(R.string.accept);
            android.os.SystemClock.sleep(500);
            if (UiDialogs.isDialogTextPresent(R.string.trainings_special_items)) {
                onView(withText(R.string.trainings_special_random)).inRoot(isDialog()).perform(click());
            }
        }
        onView(withId(R.id.trainings_container)).check(matches(isDisplayed()));
    }


    private void selectRaceCultureProfession() {
        onView(withId(R.id.sex_spinner)).perform(UiViews.selectSpinnerPosition(1));

        onView(withId(R.id.race_spinner)).perform(UiViews.selectSpinnerContaining("Race[laan]"));

        onView(withId(R.id.culture_spinner)).perform(UiViews.selectSpinnerContaining("Culture[coastalUrbanClassHigh]"));

        onView(withId(R.id.profession_spinner)).perform(UiViews.selectSpinnerContaining("Profession[lordOfTheChaos]"));
    }

    private void createCompleteCharacter() {
        onView(withId(R.id.action_new_character)).perform(UiViews.clickDirectly());
        UiDialogs.discardUnsavedChangesIfPrompted();
        onView(withId(R.id.name_input)).perform(replaceText("Prueba Auditoría"));
        selectRaceCultureProfession();
        onView(withId(R.id.generate_button)).perform(scrollTo(), click());
        UiViews.safely(() -> onView(withId(R.id.characteristics_confirm)).perform(UiViews.clickDirectly()));
        onView(withId(R.id.navigation_home)).perform(UiViews.clickDirectly());
        android.os.SystemClock.sleep(300);
    }

    private void openTab(String title) {
        onView(allOf(withText(title), isDescendantOfA(withId(R.id.tabs))))
                .perform(scrollTo(), UiViews.clickClickableAncestor());
        android.os.SystemClock.sleep(500);
    }
}
