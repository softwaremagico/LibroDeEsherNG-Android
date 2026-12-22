package com.softwaremagico.librodeesher.android.ui.trainings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.softwaremagico.librodeesher.android.AppLog;
import com.softwaremagico.librodeesher.android.R;
import com.softwaremagico.librodeesher.android.session.CharacterManager;
import com.softwaremagico.librodeesher.android.ui.components.ElementAdapter;
import com.softwaremagico.librodeesher.character.CharacterPlayer;
import com.softwaremagico.librodeesher.characteristic.CharacteristicAbbreviation;
import com.softwaremagico.librodeesher.decision.DecisionKey;
import com.softwaremagico.librodeesher.decision.DecisionKind;
import com.softwaremagico.librodeesher.exceptions.InvalidXmlElementException;
import com.softwaremagico.librodeesher.rules.RulesCatalog;
import com.softwaremagico.librodeesher.training.ChoiceGroup;
import com.softwaremagico.librodeesher.training.Training;
import com.softwaremagico.librodeesher.training.TrainingCategoryGrant;
import com.softwaremagico.librodeesher.training.TrainingSkillGrant;
import com.softwaremagico.librodeesher.training.TrainingSpellListGrant;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Legacy-style training selector: picks the trainings of the character's current level. */
public class TrainingsFragment extends Fragment {

    private TextView remainingText;
    private LinearLayout container;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_trainings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        remainingText = view.findViewById(R.id.trainings_remaining);
        container = view.findViewById(R.id.trainings_container);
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
            return;
        }
        final List<String> selected;
        final List<String> available;
        final Integer remaining;
        try {
            selected = new ArrayList<>(character.getSelectedTrainingIds());
            available = new ArrayList<>(character.getAvailableTrainingIds());
            remaining = character.getRemainingDevelopmentPoints();
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot load trainings", exception);
            remainingText.setText(getString(R.string.error_no_rules, String.valueOf(exception.getMessage())));
            return;
        }
        selected.sort(Comparator.comparing(this::trainingName));
        available.sort(Comparator.comparing(this::trainingName));
        remainingText.setText(getString(R.string.trainings_remaining, remaining == null ? 0 : remaining));

        container.addView(header(getString(R.string.trainings_selected_header)));
        if (selected.isEmpty()) {
            container.addView(empty(getString(R.string.trainings_none_selected)));
        }
        for (final String trainingId : selected) {
            addRow(character, trainingId,
                    character.getCurrentLevel().getTrainings().contains(trainingId));
        }

        container.addView(header(getString(R.string.trainings_available_header)));
        if (available.isEmpty()) {
            container.addView(empty(getString(R.string.trainings_empty)));
        }
        for (final String trainingId : available) {
            addRow(character, trainingId, false);
        }
    }

    private void addRow(CharacterPlayer character, String trainingId, boolean removable) {
        final View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_training, container, false);
        final TextView name = row.findViewById(R.id.item_training_name);
        final TextView info = row.findViewById(R.id.item_training_info);
        final ImageButton action = row.findViewById(R.id.item_training_action);
        name.setText(trainingName(trainingId));
        info.setText(trainingInfo(character, trainingId));
        if (removable) {
            action.setImageResource(R.drawable.remove);
            action.setContentDescription(getString(R.string.remove));
            action.setOnClickListener(v -> {
                if (character.removeCurrentLevelTraining(trainingId)) {
                    requireActivity().invalidateOptionsMenu();
                    render();
                } else {
                    Toast.makeText(requireContext(), R.string.trainings_error, Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            action.setImageResource(R.drawable.add);
            action.setContentDescription(getString(R.string.add));
            action.setEnabled(false);
            action.setOnClickListener(v -> addTraining(character, trainingId, action));
            try {
                action.setEnabled(character.getAvailableTrainingIds().contains(trainingId));
            } catch (InvalidXmlElementException exception) {
                AppLog.error("Cannot check training availability", exception);
            }
        }
        container.addView(row);
    }

    private void addTraining(CharacterPlayer character, String trainingId, ImageButton action) {
        try {
            if (character.addTraining(trainingId)) {
                requireActivity().invalidateOptionsMenu();
                showChoices(character, trainingId);
            } else {
                Toast.makeText(requireContext(), R.string.trainings_error, Toast.LENGTH_SHORT).show();
            }
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot add training", exception);
            Toast.makeText(requireContext(), R.string.trainings_error, Toast.LENGTH_SHORT).show();
            action.setEnabled(false);
        }
    }

    /** Asks the user for every choice the training needs before recording its grants. */
    private void showChoices(CharacterPlayer character, String trainingId) {
        final Training training;
        try {
            training = RulesCatalog.getInstance().getTraining(trainingId);
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot resolve training choices", exception);
            render();
            return;
        }
        if (training == null) {
            render();
            return;
        }
        final List<Choice> choices = new ArrayList<>();
        final List<TrainingCategoryGrant> grants = training.getCategories();
        final boolean hasGrants = grants != null && !grants.isEmpty();
        if (hasGrants) {
            for (int i = 0; i < grants.size(); i++) {
                final TrainingCategoryGrant grant = grants.get(i);
                if (grant.getCategoryOptions() != null && !grant.getCategoryOptions().isEmpty()) {
                    choices.add(new Choice(getString(R.string.trainings_category, i + 1),
                            grant.getCategoryOptions(), "category", i, -1, null));
                }
                if (grant.getSkills() != null) {
                    for (int j = 0; j < grant.getSkills().size(); j++) {
                        final TrainingSkillGrant skill = grant.getSkills().get(j);
                        if (skill.isChoice() && skill.getSkillOptions() != null) {
                            choices.add(new Choice(getString(R.string.trainings_skill, i + 1, j + 1),
                                    skill.getSkillOptions(), "skill", i, j, null));
                        }
                    }
                }
                if (grant.getSpellLists() != null) {
                    for (int j = 0; j < grant.getSpellLists().size(); j++) {
                        final TrainingSpellListGrant spellList = grant.getSpellLists().get(j);
                        if (spellList.isChoice() && spellList.getSpellListOptions() != null) {
                            choices.add(new Choice(getString(R.string.trainings_spell_list, i + 1, j + 1),
                                    spellList.getSpellListOptions(), "spellList", i, j, null));
                        }
                    }
                }
            }
        }
        addSkillChoices(choices, training.getLifeSkills(), "life");
        addSkillChoices(choices, training.getCommonSkills(), "common");
        addSkillChoices(choices, training.getProfessionalSkills(), "professional");
        addSkillChoices(choices, training.getRestrictedSkills(), "restricted");
        if (training.getCharacteristicUpgrades() != null) {
            for (int i = 0; i < training.getCharacteristicUpgrades().size(); i++) {
                final ChoiceGroup group = training.getCharacteristicUpgrades().get(i);
                if (group.getOptions() != null && !group.getOptions().isEmpty()) {
                    choices.add(new Choice(getString(R.string.trainings_characteristic, i + 1),
                            group.getOptions(), "characteristic", i, -1, group));
                }
            }
        }

        final LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        final int padding = (int) (16 * getResources().getDisplayMetrics().density);
        layout.setPadding(padding, padding, padding, padding);
        final List<Spinner> spinners = new ArrayList<>();
        for (final Choice choice : choices) {
            final TextView label = new TextView(requireContext());
            label.setText(choice.label);
            layout.addView(label);
            if (!choice.showSpinner()) {
                continue;
            }
            final Spinner spinner = new Spinner(requireContext());
            spinner.setAdapter(new ArrayAdapter<>(requireContext(),
                    android.R.layout.simple_spinner_dropdown_item, choice.options));
            spinners.add(spinner);
            layout.addView(spinner);
        }

        // Free-rank distribution for category grants (legacy "rangos a distribuir").
        final List<DistributionRow> distributions = new ArrayList<>();
        if (hasGrants) {
            addDistributionRows(character, layout, training, grants, choices, spinners, distributions);
        }

        if (choices.isEmpty() && distributions.isEmpty()) {
            if (hasGrants) {
                applyChoices(character, training, choices, new ArrayList<>(), hasGrants, distributions);
            } else {
                render();
            }
            return;
        }

        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.trainings_choices, trainingName(trainingId)))
                .setView(layout)
                .setPositiveButton(R.string.accept,
                        (dialog, which) -> applyChoices(character, training, choices, spinners, hasGrants, distributions))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void addSkillChoices(List<Choice> choices, List<ChoiceGroup> groups, String kind) {
        if (groups == null) {
            return;
        }
        for (int i = 0; i < groups.size(); i++) {
            final ChoiceGroup group = groups.get(i);
            if (group.getOptions() != null && !group.getOptions().isEmpty()) {
                choices.add(new Choice(getString(R.string.trainings_choice, kind, i + 1),
                        group.getOptions(), kind, i, -1, group));
            }
        }
    }

    private void applyChoices(CharacterPlayer character, Training training, List<Choice> choices,
                              List<Spinner> spinners, boolean hasGrants) {
        applyChoices(character, training, choices, spinners, hasGrants, new ArrayList<>());
    }

    private void applyChoices(CharacterPlayer character, Training training, List<Choice> choices,
                              List<Spinner> spinners, boolean hasGrants, List<DistributionRow> distributions) {
        final Map<Integer, String> life = new HashMap<>();
        final Map<Integer, String> common = new HashMap<>();
        final Map<Integer, String> professional = new HashMap<>();
        final Map<Integer, String> restricted = new HashMap<>();
        final Map<Integer, String> categories = new HashMap<>();
        final Map<Integer, List<String>> skills = new HashMap<>();
        final Map<Integer, List<String>> spellLists = new HashMap<>();
        final List<int[]> characteristicIndexes = new ArrayList<>();
        final List<String> characteristicValues = new ArrayList<>();
        int spinnerIndex = 0;
        for (final Choice choice : choices) {
            final String selected = choice.showSpinner() && spinnerIndex < spinners.size()
                    ? choice.options.get(spinners.get(spinnerIndex++).getSelectedItemPosition())
                    : choice.options.get(0);
            switch (choice.kind) {
                case "life":
                    life.put(choice.index, selected);
                    break;
                case "common":
                    common.put(choice.index, selected);
                    break;
                case "professional":
                    professional.put(choice.index, selected);
                    break;
                case "restricted":
                    restricted.put(choice.index, selected);
                    break;
                case "category":
                    categories.put(choice.index, selected);
                    break;
                case "skill":
                    skills.computeIfAbsent(choice.index, key -> new ArrayList<>()).add(selected);
                    break;
                case "spellList":
                    spellLists.computeIfAbsent(choice.index, key -> new ArrayList<>()).add(selected);
                    break;
                case "characteristic":
                    characteristicIndexes.add(new int[]{choice.index});
                    characteristicValues.add(selected);
                    break;
                default:
                    break;
            }
        }
        try {
            // Resolve category selections for distribution rows (they may have a single option with no spinner).
            if (hasGrants && training.getCategories() != null) {
                final List<TrainingCategoryGrant> grants = training.getCategories();
                for (int i = 0; i < grants.size(); i++) {
                    if (!categories.containsKey(i)) {
                        final TrainingCategoryGrant grant = grants.get(i);
                        final List<String> options = grant.getCategoryOptions();
                        if (options != null && options.size() == 1) {
                            categories.put(i, options.get(0));
                        }
                    }
                }
            }
            final Map<Integer, Map<String, Integer>> additionalSkillRanks = collectDistributions(distributions, false);
            final Map<Integer, Map<String, Integer>> additionalSpellListRanks = collectDistributions(distributions, true);
            character.applyTrainingSkillChoices(training, life, common, professional, restricted);
            if (hasGrants) {
                character.applyTrainingCategories(training, categories, skills, additionalSkillRanks, spellLists,
                        additionalSpellListRanks);
            }
            for (int i = 0; i < characteristicIndexes.size(); i++) {
                final int index = characteristicIndexes.get(i).length == 0 ? 0 : characteristicIndexes.get(i)[0];
                character.applyCharacteristicUpgrade(
                        DecisionKey.atLevel(DecisionKind.TRAINING_CHARACTERISTIC, training.getId(), index,
                                character.getLevel()),
                        training.getCharacteristicUpgrades().get(index),
                        CharacteristicAbbreviation.valueOf(characteristicValues.get(i)));
            }
        } catch (Exception exception) {
            AppLog.error("Cannot apply training choices", exception);
            Toast.makeText(requireContext(), R.string.trainings_error, Toast.LENGTH_LONG).show();
        }
        requireActivity().invalidateOptionsMenu();
        render();
        showSpecialItems(character, training);
    }

    private void showSpecialItems(CharacterPlayer character, Training training) {
        final List<com.softwaremagico.librodeesher.training.TrainingSpecialItem> items = training.getSpecialItems();
        if (items == null || items.isEmpty()) {
            return;
        }
        final List<String> names = new ArrayList<>();
        for (final com.softwaremagico.librodeesher.training.TrainingSpecialItem item : items) {
            final String name = item.getName() == null ? getString(R.string.trainings_special_item_unknown)
                    : item.getName().getTranslatedText();
            final String desc = (item.getDescription() == null || item.getDescription().getTranslatedText() == null
                    || item.getDescription().getTranslatedText().isEmpty())
                    ? "" : (" (" + item.getDescription().getTranslatedText() + ")");
            final int probability = item.getProbability() == null ? 0 : item.getProbability();
            names.add(getString(R.string.trainings_special_item_probability, name + desc, probability));
        }
        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle(R.string.trainings_special_items)
                .setItems(names.toArray(new String[0]), (dialog, which) -> {
                    try {
                        character.applyTrainingSpecialItem(training, which);
                        requireActivity().invalidateOptionsMenu();
                        Toast.makeText(requireContext(), R.string.creation_applied, Toast.LENGTH_SHORT).show();
                    } catch (Exception exception) {
                        AppLog.error("Cannot apply training special item", exception);
                        Toast.makeText(requireContext(), R.string.trainings_error, Toast.LENGTH_LONG).show();
                    }
                })
                .setNeutralButton(R.string.trainings_special_random, (dialog, which) ->
                        rollSpecialItems(character, training, items))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** Mirrors the legacy {@code TrainingProbability#setRandomObjects} roll exactly. */
    private void rollSpecialItems(CharacterPlayer character,
                                  com.softwaremagico.librodeesher.training.Training training,
                                  List<com.softwaremagico.librodeesher.training.TrainingSpecialItem> items) {
        int accepted = 1;
        int applied = 0;
        try {
            for (int i = 0; i < items.size(); i++) {
                final int probability = items.get(i).getProbability() == null ? 0 : items.get(i).getProbability();
                final int roll = (int) (Math.random() * 100);
                if (roll < probability / accepted) {
                    character.applyTrainingSpecialItem(training, i);
                    applied++;
                    accepted++;
                }
            }
            requireActivity().invalidateOptionsMenu();
            Toast.makeText(requireContext(), getString(R.string.trainings_special_roll, applied),
                    Toast.LENGTH_SHORT).show();
        } catch (Exception exception) {
            AppLog.error("Cannot roll training special items", exception);
            Toast.makeText(requireContext(), R.string.trainings_error, Toast.LENGTH_LONG).show();
        }
    }

    private void addDistributionRows(CharacterPlayer character, LinearLayout layout, Training training,
                                     List<TrainingCategoryGrant> grants, List<Choice> choices,
                                     List<Spinner> spinners, List<DistributionRow> distributions) {
        for (int i = 0; i < grants.size(); i++) {
            final TrainingCategoryGrant grant = grants.get(i);
            final int remainingSkillRanks = remainingFreeRanks(grant, false);
            final int remainingSpellRanks = remainingFreeRanks(grant, true);
            if (remainingSkillRanks <= 0 && remainingSpellRanks <= 0) {
                continue;
            }
            final List<String> categoryIds = resolveCategoryOptions(grant);
            if (categoryIds.isEmpty()) {
                continue;
            }
            // If the grant has a category choice spinner, rebuild options when it changes.
            final Spinner categorySpinner = findCategorySpinner(grant, i, choices, spinners);
            final boolean hasSpellListGrants = grant.getSpellLists() != null && !grant.getSpellLists().isEmpty();
            final boolean spellCategory = isSpellListCategoryGrant(grant);
            // Mirror rules: spell-list grants use spell-list path; pure spell-list-category grants without
            // nested spell lists are treated as spell-list distributions in UI.
            if (remainingSpellRanks > 0 && (hasSpellListGrants || spellCategory)) {
                addDistributionBlock(layout, i, true, remainingSpellRanks, grant, categoryIds, categorySpinner, distributions);
            } else if (remainingSkillRanks > 0 && !hasSpellListGrants) {
                addDistributionBlock(layout, i, false, remainingSkillRanks, grant, categoryIds, categorySpinner, distributions);
            }
        }
    }

    private Spinner findCategorySpinner(TrainingCategoryGrant grant, int grantIndex, List<Choice> choices,
                                        List<Spinner> spinners) {
        if (grant.getCategoryOptions() == null || grant.getCategoryOptions().size() <= 1) {
            return null;
        }
        int spinnerIndex = 0;
        for (final Choice choice : choices) {
            if (!choice.showSpinner()) {
                continue;
            }
            if ("category".equals(choice.kind) && choice.index == grantIndex && spinnerIndex < spinners.size()) {
                return spinners.get(spinnerIndex);
            }
            spinnerIndex++;
        }
        return null;
    }

    private boolean isSpellListCategoryGrant(TrainingCategoryGrant grant) {
        if (grant.getCategoryOptions() == null) {
            return false;
        }
        for (final String categoryId : grant.getCategoryOptions()) {
            if (com.softwaremagico.librodeesher.magic.MagicListType.fromCategoryId(categoryId) != null) {
                return true;
            }
        }
        return false;
    }

    private int remainingFreeRanks(TrainingCategoryGrant grant, boolean spellLists) {
        int namedRanks = 0;
        if (spellLists) {
            if (grant.getSpellLists() == null) {
                return 0;
            }
            for (final TrainingSpellListGrant g : grant.getSpellLists()) {
                namedRanks += g.getRanksToDistribute() == null ? 0 : g.getRanksToDistribute();
            }
        } else {
            if (grant.getSkills() == null) {
                return Math.max(0, grant.getRanksToDistribute() == null ? 0 : grant.getRanksToDistribute());
            }
            for (final TrainingSkillGrant g : grant.getSkills()) {
                namedRanks += g.getRanksToDistribute() == null ? 0 : g.getRanksToDistribute();
            }
        }
        final int total = grant.getRanksToDistribute() == null ? 0 : grant.getRanksToDistribute();
        return Math.max(0, total - namedRanks);
    }

    private List<String> resolveCategoryOptions(TrainingCategoryGrant grant) {
        final List<String> result = new ArrayList<>();
        if (grant.getCategoryOptions() == null) {
            return result;
        }
        // Expand wildcards conservatively: include all listed options as-is; dynamic categories resolve by id.
        for (final String id : grant.getCategoryOptions()) {
            if (id != null && !id.isEmpty() && !result.contains(id)) {
                result.add(id);
            }
        }
        return result;
    }

    private void addDistributionBlock(LinearLayout layout, int grantIndex, boolean spellListBlock, int remainingRanks,
                                      TrainingCategoryGrant grant, List<String> categoryIds, Spinner categorySpinner,
                                      List<DistributionRow> distributions) {
        final TextView label = new TextView(requireContext());
        label.setText(getString(spellListBlock ? R.string.trainings_distribute_spell_lists
                : R.string.trainings_distribute_skills, remainingRanks));
        label.setPadding(0, 8, 0, 2);
        layout.addView(label);

        final List<String> named = namedIds(grant, spellListBlock);
        final int maxSkills = grant.getMaxSkills() == null ? Integer.MAX_VALUE : grant.getMaxSkills();
        final int minSkills = grant.getMinSkills() == null ? 0 : grant.getMinSkills();
        final int maxAdditional = Math.max(0, maxSkills == Integer.MAX_VALUE ? Integer.MAX_VALUE : maxSkills - named.size());
        final int minAdditional = Math.max(0, minSkills - named.size());
        // If no additional skill/list slots are allowed, this UI cannot satisfy remaining ranks;
        // leave it to the rules (existing behaviour) rather than sending an invalid selection.
        if (maxAdditional == 0) {
            final TextView empty = new TextView(requireContext());
            empty.setText(R.string.trainings_no_distributable_options);
            layout.addView(empty);
            return;
        }
        // Build rows container so we can refresh options when category changes.
        final LinearLayout rowsContainer = new LinearLayout(requireContext());
        rowsContainer.setOrientation(LinearLayout.VERTICAL);
        layout.addView(rowsContainer);

        final List<Spinner> optionSpinners = new ArrayList<>();
        final List<Spinner> rankSpinners = new ArrayList<>();
        final List<String> currentOptionIds = new ArrayList<>();

        final Runnable rebuild = () -> {
            rowsContainer.removeAllViews();
            optionSpinners.clear();
            rankSpinners.clear();
            currentOptionIds.clear();
            final String selectedCategoryId = selectedCategoryId(categoryIds, categorySpinner);
            // For spell lists the category choice is irrelevant; for skills it matters when the grant offers multiple categories.
            final List<String> optionIds = spellListBlock ? spellListOptionIds(grant)
                    : (categoryIds.size() > 1 ? skillOptionIdsForCategorySafe(selectedCategoryId) : skillOptionIds(grant, categoryIds.size() == 1 ? categoryIds.get(0) : selectedCategoryId));
            // Remove named ids (already done by skillOptionIds but do for category-specific path too)
            final List<String> namedIds = namedIds(grant, spellListBlock);
            optionIds.removeAll(namedIds);
            final List<String> unique = new ArrayList<>();
            for (final String id : optionIds) {
                if (!unique.contains(id)) {
                    unique.add(id);
                }
            }
            currentOptionIds.addAll(unique);
            if (unique.isEmpty()) {
                final TextView empty = new TextView(requireContext());
                empty.setText(R.string.trainings_no_distributable_options);
                rowsContainer.addView(empty);
                return;
            }
            int rows = Math.max(minAdditional, 1);
            rows = Math.min(rows, unique.size());
            rows = Math.max(rows, Math.min(remainingRanks, unique.size()));
            rows = Math.min(rows, maxAdditional);
            if (rows <= 0) {
                rows = Math.min(1, unique.size());
            }
            // Default distribution: spread ranks across rows so the sum matches remainingRanks and
            // we use at least `rows` entries when possible.
            final int[] defaults = new int[rows];
            int left = remainingRanks;
            for (int r = 0; r < rows; r++) {
                final int remainingRows = rows - r;
                // give at least 1 to each row when possible, otherwise spread remaining.
                int value = remainingRows > 0 ? left / remainingRows : 0;
                if (value == 0 && left > 0) {
                    value = 1;
                }
                if (value > left) {
                    value = left;
                }
                defaults[r] = value;
                left -= value;
            }
            // If anything left (shouldn't happen), dump into first.
            if (left > 0 && rows > 0) {
                defaults[0] += left;
            }
            for (int r = 0; r < rows; r++) {
                final LinearLayout row = new LinearLayout(requireContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                final Spinner optionSpinner = new Spinner(requireContext());
                final List<String> names = new ArrayList<>();
                for (final String id : unique) {
                    names.add(resolveName(id, spellListBlock));
                }
                optionSpinner.setAdapter(new ArrayAdapter<>(requireContext(),
                        android.R.layout.simple_spinner_dropdown_item, names));
                if (r < names.size()) {
                    optionSpinner.setSelection(r);
                }
                final Spinner rankSpinner = new Spinner(requireContext());
                final List<Integer> rankValues = new ArrayList<>();
                for (int v = 0; v <= remainingRanks; v++) {
                    rankValues.add(v);
                }
                rankSpinner.setAdapter(new ArrayAdapter<>(requireContext(),
                        android.R.layout.simple_spinner_dropdown_item, rankValues));
                final int def = Math.max(0, Math.min(remainingRanks, defaults[r]));
                rankSpinner.setSelection(def);
                row.addView(optionSpinner, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f));
                row.addView(rankSpinner, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                rowsContainer.addView(row);
                optionSpinners.add(optionSpinner);
                rankSpinners.add(rankSpinner);
            }
        };

        rebuild.run();
        if (categorySpinner != null && !spellListBlock) {
            categorySpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                    rebuild.run();
                }

                @Override
                public void onNothingSelected(android.widget.AdapterView<?> parent) {
                }
            });
        }
        distributions.add(new DistributionRow(grantIndex, spellListBlock, remainingRanks, currentOptionIds, optionSpinners, rankSpinners));
    }

    private String selectedCategoryId(List<String> categoryIds, Spinner categorySpinner) {
        if (categoryIds.isEmpty()) {
            return null;
        }
        if (categorySpinner != null) {
            final int pos = categorySpinner.getSelectedItemPosition();
            if (pos >= 0 && pos < categoryIds.size()) {
                return categoryIds.get(pos);
            }
        }
        return categoryIds.get(0);
    }

    private List<String> skillOptionIds(TrainingCategoryGrant grant, String categoryId) {
        final List<String> ids = new ArrayList<>();
        try {
            if (categoryId == null) {
                // Multiple possible categories: union of all their skills.
                for (final String opt : grant.getCategoryOptions()) {
                    ids.addAll(skillOptionIdsForCategory(opt));
                }
            } else {
                ids.addAll(skillOptionIdsForCategory(categoryId));
            }
        } catch (Exception exception) {
            AppLog.error("Cannot resolve category skills for distribution", exception);
        }
        final List<String> named = namedIds(grant, false);
        ids.removeAll(named);
        // unique preserve order
        final List<String> unique = new ArrayList<>();
        for (final String id : ids) {
            if (!unique.contains(id)) {
                unique.add(id);
            }
        }
        return unique;
    }

    private List<String> skillOptionIdsForCategory(String categoryId) throws InvalidXmlElementException {
        final List<String> ids = new ArrayList<>();
        final com.softwaremagico.librodeesher.category.Category category = RulesCatalog.getInstance().getCategory(categoryId);
        if (category == null) {
            return ids;
        }
        if (category.hasDynamicSkills()) {
            ids.addAll(getWeaponSkillIds(categoryId));
        } else if (category.getSkills() != null) {
            ids.addAll(category.getSkills());
        }
        return ids;
    }

    private List<String> getWeaponSkillIds(String categoryId) throws InvalidXmlElementException {
        final List<String> ids = new ArrayList<>();
        for (final com.softwaremagico.librodeesher.weapon.Weapon weapon : RulesCatalog.getInstance().getWeapons()) {
            if (categoryId.equals(weapon.getCategoryId())) {
                ids.add(weapon.getId());
            }
        }
        return ids;
    }

    private List<String> skillOptionIdsForCategorySafe(String categoryId) {
        try {
            return skillOptionIdsForCategory(categoryId);
        } catch (Exception exception) {
            AppLog.error("Cannot resolve skills for category " + categoryId, exception);
            return new ArrayList<>();
        }
    }

    private List<String> spellListOptionIds(TrainingCategoryGrant grant) {
        final List<String> ids = new ArrayList<>();
        if (grant.getSpellLists() != null) {
            for (final TrainingSpellListGrant g : grant.getSpellLists()) {
                if (g.getSpellListOptions() != null) {
                    for (final String id : g.getSpellListOptions()) {
                        if (!ids.contains(id)) {
                            ids.add(id);
                        }
                    }
                }
            }
        }
        ids.removeAll(namedIds(grant, true));
        // Fallback: if grant has no nested spell list options (e.g. listsBasicOfSpells with free ranks),
        // offer all spell lists known for the grant's category options.
        if (ids.isEmpty() && grant.getCategoryOptions() != null) {
            for (final String categoryId : grant.getCategoryOptions()) {
                try {
                    final com.softwaremagico.librodeesher.magic.MagicListType type = com.softwaremagico.librodeesher.magic.MagicListType.fromCategoryId(categoryId);
                    if (type != null) {
                        for (final com.softwaremagico.librodeesher.magic.MagicSpellList list : RulesCatalog.getInstance().getSpellLists()) {
                            // Keep it simple: for BASIC category offer all catalog lists; for others also all.
                            // The rules layer will validate the exact choice.
                            if (!ids.contains(list.getId())) {
                                ids.add(list.getId());
                            }
                        }
                    } else {
                        // Non-magic category: no spell list options.
                    }
                } catch (Exception ignored) {
                    // ignore
                }
            }
        }
        ids.removeAll(namedIds(grant, true));
        return ids;
    }

    private List<String> namedIds(TrainingCategoryGrant grant, boolean spellListBlock) {
        final List<String> named = new ArrayList<>();
        if (spellListBlock) {
            if (grant.getSpellLists() != null) {
                for (final TrainingSpellListGrant g : grant.getSpellLists()) {
                    if (!g.isChoice() && g.getSpellListOptions() != null && !g.getSpellListOptions().isEmpty()) {
                        named.add(g.getSpellListOptions().get(0));
                    }
                }
            }
        } else {
            if (grant.getSkills() != null) {
                for (final TrainingSkillGrant g : grant.getSkills()) {
                    if (!g.isChoice() && g.getSkillOptions() != null && !g.getSkillOptions().isEmpty()) {
                        named.add(g.getSkillOptions().get(0));
                    }
                }
            }
        }
        return named;
    }

    private String resolveName(String id, boolean spellList) {
        try {
            if (spellList) {
                final com.softwaremagico.librodeesher.magic.MagicSpellList list = RulesCatalog.getInstance().getSpellList(id);
                if (list != null) {
                    return ElementAdapter.displayName(list);
                }
            } else {
                final com.softwaremagico.librodeesher.skill.Skill skill = RulesCatalog.getInstance().getSkill(id);
                if (skill != null) {
                    return ElementAdapter.displayName(skill);
                }
            }
        } catch (Exception ignored) {
            // Fall back to raw id.
        }
        return id;
    }

    private Map<Integer, Map<String, Integer>> collectDistributions(List<DistributionRow> rows, boolean spellListBlock) {
        final Map<Integer, Map<String, Integer>> result = new HashMap<>();
        for (final DistributionRow row : rows) {
            if (row.spellListBlock != spellListBlock) {
                continue;
            }
            final Map<String, Integer> map = result.computeIfAbsent(row.grantIndex, k -> new HashMap<>());
            for (int i = 0; i < row.optionSpinners.size() && i < row.rankSpinners.size(); i++) {
                final int optionPos = row.optionSpinners.get(i).getSelectedItemPosition();
                final int rank = (Integer) row.rankSpinners.get(i).getSelectedItem();
                if (rank <= 0 || optionPos < 0 || optionPos >= row.optionIds.size()) {
                    continue;
                }
                final String id = row.optionIds.get(optionPos);
                map.put(id, map.getOrDefault(id, 0) + rank);
            }
            // remove empty
            if (map.isEmpty()) {
                result.remove(row.grantIndex);
            }
        }
        return result.isEmpty() ? null : result;
    }

    private static final class DistributionRow {
        private final int grantIndex;
        private final boolean spellListBlock;
        private final int remainingRanks;
        private final List<String> optionIds;
        private final List<Spinner> optionSpinners;
        private final List<Spinner> rankSpinners;

        private DistributionRow(int grantIndex, boolean spellListBlock, int remainingRanks, List<String> optionIds,
                                List<Spinner> optionSpinners, List<Spinner> rankSpinners) {
            this.grantIndex = grantIndex;
            this.spellListBlock = spellListBlock;
            this.remainingRanks = remainingRanks;
            this.optionIds = optionIds;
            this.optionSpinners = optionSpinners;
            this.rankSpinners = rankSpinners;
        }
    }

    private static final class Choice {
        private final String label;
        private final List<String> options;
        private final String kind;
        private final int index;
        @SuppressWarnings("unused")
        private final int subIndex;
        @SuppressWarnings("unused")
        private final ChoiceGroup group;

        private Choice(String label, List<String> options, String kind, int index, int subIndex,
                       ChoiceGroup group) {
            this.label = label;
            this.options = options;
            this.kind = kind;
            this.index = index;
            this.subIndex = subIndex;
            this.group = group;
        }

        private boolean showSpinner() {
            return options.size() > 1;
        }
    }

    private String trainingInfo(CharacterPlayer character, String trainingId) {
        final StringBuilder info = new StringBuilder();
        try {
            final Integer cost = character.getTrainingDevelopmentCost(trainingId);
            info.append(getString(R.string.trainings_cost, cost == null ? 0 : cost));
            if (character.isTrainingFavouredByProfession(trainingId)) {
                info.append(" · ").append(getString(R.string.trainings_favoured));
            }
            final Training training = RulesCatalog.getInstance().getTraining(trainingId);
            if (training != null && training.getTrainingTimeInMonths() != null) {
                info.append(" · ").append(getString(R.string.trainings_months,
                        training.getTrainingTimeInMonths()));
            }
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot describe training " + trainingId, exception);
        }
        return info.toString();
    }

    private String trainingName(String trainingId) {
        try {
            final Training training = RulesCatalog.getInstance().getTraining(trainingId);
            if (training != null) {
                return ElementAdapter.displayName(training);
            }
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot resolve training " + trainingId, exception);
        }
        return trainingId;
    }

    private TextView header(String text) {
        final TextView header = new TextView(requireContext());
        header.setText(text);
        header.setPadding(0, 12, 0, 4);
        header.setAllCaps(true);
        return header;
    }

    private TextView empty(String text) {
        final TextView empty = new TextView(requireContext());
        empty.setText(text);
        empty.setPadding(0, 8, 0, 8);
        return empty;
    }
}
