package com.softwaremagico.librodeesher.android.ui.skills;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.softwaremagico.librodeesher.android.AppLog;
import com.softwaremagico.librodeesher.android.R;
import com.softwaremagico.librodeesher.android.session.CharacterManager;
import com.softwaremagico.librodeesher.android.ui.components.ElementAdapter;
import com.softwaremagico.librodeesher.character.CharacterPlayer;
import com.softwaremagico.librodeesher.category.Category;
import com.softwaremagico.librodeesher.exceptions.InvalidXmlElementException;
import com.softwaremagico.librodeesher.random.RandomCharacterPlayer;
import com.softwaremagico.librodeesher.rules.RulesCatalog;
import com.softwaremagico.librodeesher.skill.Skill;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Spends the selected character's remaining development points on the current level's skills.
 * Categories are shown as an accordion: tapping a category expands its skills inline and collapses
 * any previously expanded category (ThinkMachine-style detail disclosure).
 */
public class SkillsFragment extends Fragment {

    private TextView remainingText;
    private Spinner categorySpinner;
    private TextView emptyText;
    private LinearLayout container;

    private final List<String> categoryIds = new ArrayList<>();
    private final Map<String, List<Skill>> skillsByCategory = new LinkedHashMap<>();
    private String selectedCategoryId;
    private boolean populatingSpinner;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_skills, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        remainingText = view.findViewById(R.id.accordion_remaining);
        categorySpinner = view.findViewById(R.id.accordion_category_spinner);
        emptyText = view.findViewById(R.id.accordion_empty);
        container = view.findViewById(R.id.accordion_container);
        view.findViewById(R.id.skills_favourites).setOnClickListener(v -> showFavouritesDialog());
        view.findViewById(R.id.skills_recommended).setOnClickListener(v -> toggleRecommended());
        view.findViewById(R.id.skills_generalize).setOnClickListener(v ->
                chooseSkill(R.string.skills_generalize, this::generalize));
        view.findViewById(R.id.skills_specialize).setOnClickListener(v ->
                chooseSkill(R.string.skills_specialize, this::specialize));
        view.findViewById(R.id.skills_bulk).setOnClickListener(v -> showBulkRanksDialog());
        view.findViewById(R.id.skills_random).setOnClickListener(v -> spendRanksRandomly());
        categorySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View selectedView, int position, long id) {
                if (populatingSpinner || position < 0 || position >= categoryIds.size()) {
                    return;
                }
                selectedCategoryId = categoryIds.get(position);
                renderSkills();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // Nothing to do.
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        container.removeAllViews();
        final CharacterPlayer character = CharacterManager.getInstance().getSelectedCharacter();
        if (character.getRaceId() == null || character.getLevel() == 0) {
            remainingText.setText(R.string.sheet_no_character);
            categorySpinner.setVisibility(View.GONE);
            emptyText.setVisibility(View.GONE);
            return;
        }
        final int remaining;
        final List<Skill> editable;
        try {
            remaining = character.getRemainingDevelopmentPoints();
            editable = editableSkills(character);
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot load skills", exception);
            remainingText.setText(getString(R.string.error_no_rules, String.valueOf(exception.getMessage())));
            categorySpinner.setVisibility(View.GONE);
            emptyText.setVisibility(View.GONE);
            return;
        }
        remainingText.setText(getString(R.string.skills_remaining, remaining));
        group(editable);
        if (categoryIds.isEmpty()) {
            categorySpinner.setVisibility(View.GONE);
            emptyText.setVisibility(View.VISIBLE);
            return;
        }
        emptyText.setVisibility(View.GONE);
        categorySpinner.setVisibility(View.GONE); // accordion replaces the spinner
        if (selectedCategoryId != null && !categoryIds.contains(selectedCategoryId)) {
            selectedCategoryId = null;
        }
        renderSkills();
    }

    private void renderSkills() {
        container.removeAllViews();
        final CharacterPlayer character = CharacterManager.getInstance().getSelectedCharacter();
        final int remaining;
        try {
            remaining = character.getRemainingDevelopmentPoints();
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot load development points", exception);
            return;
        }
        for (final String categoryId : categoryIds) {
            addCategorySection(character, categoryId, remaining);
        }
    }

    private void addCategorySection(CharacterPlayer character, String categoryId, int remaining) {
        final boolean expanded = categoryId.equals(selectedCategoryId);
        final View header = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_category_accordion, container, false);
        final TextView expandView = header.findViewById(R.id.item_category_expand);
        final TextView nameView = header.findViewById(R.id.item_category_name);
        final TextView ranksView = header.findViewById(R.id.item_category_ranks);
        final TextView costView = header.findViewById(R.id.item_category_cost);
        final ImageButton minus = header.findViewById(R.id.item_category_minus);
        final ImageButton plus = header.findViewById(R.id.item_category_plus);

        expandView.setText(expanded ? "▾" : "▸");
        nameView.setText(categoryName(categoryId));
        try {
            final int ranks = character.getCurrentLevelCategoryRanks(categoryId);
            final Integer cost = character.getCategoryDevelopmentCost(categoryId, ranks);
            ranksView.setText(String.valueOf(ranks));
            costView.setText(cost == null ? "-" : String.valueOf(cost));
            minus.setEnabled(ranks > 0);
            minus.setOnClickListener(v -> changeCategoryRanks(categoryId, ranks - 1));
            plus.setEnabled(cost != null && cost <= remaining);
            plus.setOnClickListener(v -> changeCategoryRanks(categoryId, ranks + 1));
        } catch (Exception exception) {
            ranksView.setText("-");
            costView.setText("-");
            minus.setEnabled(false);
            plus.setEnabled(false);
        }

        // Toggle expand/collapse. Only one category shows its skills at a time.
        final View.OnClickListener toggle = v -> {
            selectedCategoryId = expanded ? null : categoryId;
            renderSkills();
        };
        header.setOnClickListener(toggle);
        nameView.setOnClickListener(toggle);
        expandView.setOnClickListener(toggle);
        container.addView(header);

        if (!expanded) {
            return;
        }
        final List<Skill> skills = skillsByCategory.get(categoryId);
        if (skills == null || skills.isEmpty()) {
            final TextView empty = new TextView(requireContext());
            empty.setText(R.string.skills_no_skills);
            empty.setPadding(dp(28), dp(4), dp(16), dp(8));
            container.addView(empty);
            return;
        }
        final LinearLayout skillsContainer = new LinearLayout(requireContext());
        skillsContainer.setOrientation(LinearLayout.VERTICAL);
        skillsContainer.setPadding(dp(12), 0, 0, dp(4));
        for (final Skill skill : skills) {
            try {
                addSkillRow(character, skillsContainer, skill, remaining);
            } catch (InvalidXmlElementException exception) {
                AppLog.error("Cannot render skill " + skill.getId(), exception);
            }
        }
        container.addView(skillsContainer);
    }

    private int dp(int value) {
        final float density = getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }

    private void addSkillRow(CharacterPlayer character, LinearLayout target, Skill skill, int remaining)
            throws InvalidXmlElementException {
        final int ranks = character.getSkillCurrentLevelRanks(skill.getId());
        final Integer cost = character.getSkillDevelopmentCost(skill.getId(), ranks);

        final View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_skill, target, false);
        final TextView nameView = row.findViewById(R.id.item_skill_name);
        final TextView infoView = row.findViewById(R.id.item_skill_info);
        final TextView ranksView = row.findViewById(R.id.item_skill_ranks);
        final View minus = row.findViewById(R.id.item_skill_minus);
        final View plus = row.findViewById(R.id.item_skill_plus);

        nameView.setText(ElementAdapter.displayName(skill));
        infoView.setText(getString(R.string.skills_rank_cost, ranks, cost == null ? "-" : String.valueOf(cost)));
        ranksView.setText(String.valueOf(ranks));

        minus.setEnabled(ranks > 0);
        minus.setOnClickListener(v -> changeRanks(skill, ranks - 1));
        plus.setEnabled(cost != null && cost <= remaining);
        plus.setOnClickListener(v -> changeRanks(skill, ranks + 1));
        target.addView(row);
    }

    private List<Skill> editableSkills(CharacterPlayer character) throws InvalidXmlElementException {
        try {
            final Set<String> available = new HashSet<>(character.getAvailableSkillIds());
            final List<Skill> skills = new ArrayList<>();
            for (final Skill skill : RulesCatalog.getInstance().getSkills()) {
                if (available.contains(skill.getId()) || character.getSkillCurrentLevelRanks(skill.getId()) > 0
                        || (character.getProfession() != null)) {
                    skills.add(skill);
                }
            }
            if (skills.isEmpty()) {
                skills.addAll(RulesCatalog.getInstance().getSkills());
            }
            return skills;
        } catch (Exception e) {
            return new ArrayList<>(RulesCatalog.getInstance().getSkills());
        }
    }

    private void group(List<Skill> editable) {
        categoryIds.clear();
        skillsByCategory.clear();
        try {
            for (final Category category : RulesCatalog.getInstance().getCategories()) {
                skillsByCategory.put(category.getId(), new ArrayList<>());
            }
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot load categories", exception);
        }
        for (final Skill skill : editable) {
            skillsByCategory.computeIfAbsent(skill.getCategoryId(), key -> new ArrayList<>()).add(skill);
        }
        for (final List<Skill> skills : skillsByCategory.values()) {
            skills.sort(Comparator.comparing(ElementAdapter::displayName));
        }
        categoryIds.addAll(skillsByCategory.keySet());
        categoryIds.sort(Comparator.comparing(this::categoryName));
    }

    private List<String> categoryNames() {
        final List<String> names = new ArrayList<>();
        for (final String categoryId : categoryIds) {
            names.add(categoryName(categoryId));
        }
        return names;
    }

    private String categoryName(String categoryId) {
        try {
            final Category category = RulesCatalog.getInstance().getCategory(categoryId);
            if (category != null && category.getName() != null && category.getName().getTranslatedText() != null) {
                return category.getName().getTranslatedText();
            }
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot resolve category " + categoryId, exception);
        }
        return categoryId;
    }

    private void changeCategoryRanks(String categoryId, int ranks) {
        if (ranks < 0) {
            return;
        }
        try {
            if (CharacterManager.getInstance().getSelectedCharacter().setCurrentLevelCategoryRanks(categoryId, ranks)) {
                requireActivity().invalidateOptionsMenu();
                render();
            } else {
                Toast.makeText(requireContext(), R.string.skills_error, Toast.LENGTH_SHORT).show();
            }
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot change category ranks", exception);
            Toast.makeText(requireContext(), R.string.skills_error, Toast.LENGTH_SHORT).show();
        }
    }

    private void changeRanks(Skill skill, int ranks) {
        if (ranks < 0) {
            return;
        }
        try {
            if (CharacterManager.getInstance().getSelectedCharacter().setCurrentLevelSkillRanks(skill.getId(), ranks)) {
                requireActivity().invalidateOptionsMenu();
                render();
            } else {
                Toast.makeText(requireContext(), R.string.skills_error, Toast.LENGTH_SHORT).show();
            }
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot change skill ranks", exception);
            Toast.makeText(requireContext(), R.string.skills_error, Toast.LENGTH_SHORT).show();
        }
    }

    private List<Skill> currentSkills() {
        if (selectedCategoryId == null && !categoryIds.isEmpty()) {
            selectedCategoryId = categoryIds.get(0);
        }
        final List<Skill> skills = skillsByCategory.get(selectedCategoryId);
        return skills == null ? new ArrayList<>() : skills;
    }

    private void showFavouritesDialog() {
        final List<Skill> skills = currentSkills();
        if (skills.isEmpty()) {
            Toast.makeText(requireContext(), R.string.skills_select_category, Toast.LENGTH_SHORT).show();
            return;
        }
        final CharacterPlayer character = CharacterManager.getInstance().getSelectedCharacter();
        final CharSequence[] labels = new CharSequence[skills.size()];
        final boolean[] checked = new boolean[skills.size()];
        final List<String> favourites;
        try {
            favourites = character.getFavouriteSkillIds();
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot load favourite skills", exception);
            Toast.makeText(requireContext(), R.string.skills_error, Toast.LENGTH_SHORT).show();
            return;
        }
        for (int i = 0; i < skills.size(); i++) {
            labels[i] = ElementAdapter.displayName(skills.get(i));
            checked[i] = favourites.contains(skills.get(i).getId());
        }
        final boolean[] selection = checked.clone();
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.skills_favourites)
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> selection[which] = isChecked)
                .setPositiveButton(R.string.age_apply, (dialog, which) -> {
                    for (int i = 0; i < skills.size(); i++) {
                        if (selection[i]) {
                            character.addFavouriteSkill(skills.get(i).getId());
                        } else {
                            character.removeFavouriteSkill(skills.get(i).getId());
                        }
                    }
                    requireActivity().invalidateOptionsMenu();
                    render();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void toggleRecommended() {
        final CharacterPlayer character = CharacterManager.getInstance().getSelectedCharacter();
        character.setRecommendedFavouriteSkillsIncluded(!character.isRecommendedFavouriteSkillsIncluded());
        requireActivity().invalidateOptionsMenu();
        Toast.makeText(requireContext(), R.string.skills_updated, Toast.LENGTH_SHORT).show();
    }

    @FunctionalInterface
    private interface SkillAction {
        void apply(Skill skill) throws InvalidXmlElementException;
    }

    private void chooseSkill(int title, SkillAction action) {
        final List<Skill> skills = currentSkills();
        if (skills.isEmpty()) {
            Toast.makeText(requireContext(), R.string.skills_select_category, Toast.LENGTH_SHORT).show();
            return;
        }
        final CharSequence[] labels = new CharSequence[skills.size()];
        for (int i = 0; i < skills.size(); i++) {
            labels[i] = ElementAdapter.displayName(skills.get(i));
        }
        new AlertDialog.Builder(requireContext())
                .setTitle(title)
                .setItems(labels, (dialog, which) -> {
                    try {
                        action.apply(skills.get(which));
                        requireActivity().invalidateOptionsMenu();
                        render();
                    } catch (InvalidXmlElementException exception) {
                        AppLog.error("Cannot apply skill action", exception);
                        Toast.makeText(requireContext(), R.string.skills_error, Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void generalize(Skill skill) throws InvalidXmlElementException {
        CharacterManager.getInstance().getSelectedCharacter().generalizeSkill(skill.getId());
    }

    private void specialize(Skill skill) throws InvalidXmlElementException {
        final EditText input = new EditText(requireContext());
        input.setHint(R.string.skills_specialization_hint);
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.skills_specialize)
                .setView(input)
                .setPositiveButton(R.string.add, (dialog, which) -> {
                    final String specialization = input.getText().toString().trim();
                    if (specialization.isEmpty()) {
                        return;
                    }
                    try {
                        CharacterManager.getInstance().getSelectedCharacter()
                                .addSkillSpecialization(skill.getId(), specialization);
                        requireActivity().invalidateOptionsMenu();
                        render();
                    } catch (InvalidXmlElementException | IllegalArgumentException exception) {
                        // The rules engine rejects specialization identifiers that are not
                        // defined for the skill; an invalid user input must not crash the app.
                        AppLog.error("Cannot specialize skill", exception);
                        Toast.makeText(requireContext(), R.string.skills_error, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showBulkRanksDialog() {
        if (selectedCategoryId == null && !categoryIds.isEmpty()) {
            selectedCategoryId = categoryIds.get(0);
        }
        if (selectedCategoryId == null) {
            Toast.makeText(requireContext(), R.string.skills_select_category, Toast.LENGTH_SHORT).show();
            return;
        }
        final EditText input = new EditText(requireContext());
        input.setHint(R.string.skills_ranks_hint);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.skills_bulk)
                .setView(input)
                .setPositiveButton(R.string.add, (dialog, which) -> {
                    try {
                        final int ranks = Integer.parseInt(input.getText().toString().trim());
                        if (CharacterManager.getInstance().getSelectedCharacter()
                                .setCurrentLevelCategoryRanks(selectedCategoryId, ranks)) {
                            requireActivity().invalidateOptionsMenu();
                            render();
                        } else {
                            Toast.makeText(requireContext(), R.string.skills_error, Toast.LENGTH_SHORT).show();
                        }
                    } catch (NumberFormatException | InvalidXmlElementException exception) {
                        AppLog.error("Cannot set category ranks", exception);
                        Toast.makeText(requireContext(), R.string.skills_error, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void spendRanksRandomly() {
        try {
            final CharacterPlayer character = CharacterManager.getInstance().getSelectedCharacter();
            RandomCharacterPlayer.setRandomRanks(character, 0, null, 0, character.getLevel(), null, null);
            requireActivity().invalidateOptionsMenu();
            render();
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot spend ranks randomly", exception);
            Toast.makeText(requireContext(), R.string.skills_error, Toast.LENGTH_SHORT).show();
        }
    }
}
