package com.softwaremagico.librodeesher.android.ui.creation;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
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
import com.softwaremagico.librodeesher.culture.Culture;
import com.softwaremagico.librodeesher.exceptions.InvalidXmlElementException;
import com.softwaremagico.librodeesher.race.Race;
import com.softwaremagico.librodeesher.race.RaceLanguage;
import com.softwaremagico.librodeesher.rules.RulesCatalog;
import com.softwaremagico.librodeesher.training.TrainingCategoryGrant;
import com.softwaremagico.librodeesher.training.TrainingSkillGrant;
import com.softwaremagico.librodeesher.training.TrainingSpellListGrant;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Guided culture screen: adolescence ranks, hobbies, languages and typical weapon order. */
public class CultureDetailsFragment extends Fragment {

    private LinearLayout container;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_culture_details, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        container = view.findViewById(R.id.culture_container);
        view.findViewById(R.id.culture_random).setOnClickListener(v -> generateAll());
    }

    @Override
    public void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        container.removeAllViews();
        final CharacterPlayer character = CharacterManager.getInstance().getSelectedCharacter();
        if (character.getRaceId() == null || character.getCultureId() == null) {
            container.addView(label(getString(R.string.sheet_no_character)));
            return;
        }
        final Culture culture;
        final Race race;
        try {
            culture = character.getCulture();
            race = character.getRace();
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot load culture", exception);
            container.addView(label(getString(R.string.error_no_rules, String.valueOf(exception.getMessage()))));
            return;
        }
        if (culture == null) {
            container.addView(label(getString(R.string.sheet_no_character)));
            return;
        }
        container.addView(header(ElementAdapter.displayName(culture)));
        if (culture.getTypicalWeaponIds() != null && !culture.getTypicalWeaponIds().isEmpty()) {
            container.addView(header(getString(R.string.culture_weapons)));
            container.addView(label(String.join(" → ", culture.getTypicalWeaponIds())));
        }

        final List<TrainingCategoryGrant> grants;
        try {
            grants = character.getResolvedAdolescenceRanks(culture);
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot resolve adolescence ranks", exception);
            container.addView(label(getString(R.string.error_no_rules, String.valueOf(exception.getMessage()))));
            return;
        }
        if (grants != null && !grants.isEmpty()) {
            container.addView(header(getString(R.string.culture_adolescence)));
            final List<Spinner> categorySpinners = new ArrayList<>();
            final List<Integer> categorySpinnerGrantIndexes = new ArrayList<>();
            final List<ChoiceRow> choiceRows = new ArrayList<>();
            final List<GrantDistributionRow> distributions = new ArrayList<>();
            for (int i = 0; i < grants.size(); i++) {
                final TrainingCategoryGrant grant = grants.get(i);
                final List<String> options = grant.getCategoryOptions();
                if (options == null || options.isEmpty()) {
                    continue;
                }
                container.addView(label(getString(R.string.culture_grant, i + 1)));
                if (options.size() > 1) {
                    final Spinner spinner = new Spinner(requireContext());
                    spinner.setAdapter(new ArrayAdapter<>(requireContext(),
                            android.R.layout.simple_spinner_dropdown_item, options));
                    categorySpinners.add(spinner);
                    categorySpinnerGrantIndexes.add(i);
                    container.addView(spinner);
                } else {
                    container.addView(label(resolveName(options.get(0), false)));
                }

                if (grant.getSkills() != null) {
                    for (int j = 0; j < grant.getSkills().size(); j++) {
                        final TrainingSkillGrant skillGrant = grant.getSkills().get(j);
                        final List<String> skillOptions = skillGrant.getSkillOptions();
                        if (skillOptions == null || skillOptions.size() <= 1) {
                            continue;
                        }
                        container.addView(label(getString(R.string.trainings_skill, i + 1, j + 1)));
                        final Spinner skillSpinner = new Spinner(requireContext());
                        skillSpinner.setAdapter(new ArrayAdapter<>(requireContext(),
                                android.R.layout.simple_spinner_dropdown_item, displayNames(skillOptions, false)));
                        container.addView(skillSpinner);
                        choiceRows.add(new ChoiceRow(i, j, false, skillOptions, skillSpinner));
                    }
                }
                if (grant.getSpellLists() != null) {
                    for (int j = 0; j < grant.getSpellLists().size(); j++) {
                        final TrainingSpellListGrant listGrant = grant.getSpellLists().get(j);
                        final List<String> listOptions = listGrant.getSpellListOptions();
                        if (listOptions == null || listOptions.size() <= 1) {
                            continue;
                        }
                        container.addView(label(getString(R.string.trainings_spell_list, i + 1, j + 1)));
                        final Spinner listSpinner = new Spinner(requireContext());
                        listSpinner.setAdapter(new ArrayAdapter<>(requireContext(),
                                android.R.layout.simple_spinner_dropdown_item, displayNames(listOptions, true)));
                        container.addView(listSpinner);
                        choiceRows.add(new ChoiceRow(i, j, true, listOptions, listSpinner));
                    }
                }
            }
            final Runnable apply = () -> applyAdolescence(character, culture, grants, categorySpinners,
                    categorySpinnerGrantIndexes, choiceRows, distributions);
            final AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    apply.run();
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {
                }
            };
            for (final Spinner spinner : categorySpinners) {
                spinner.setOnItemSelectedListener(listener);
            }
            for (final ChoiceRow row : choiceRows) {
                row.spinner.setOnItemSelectedListener(listener);
            }
            // Free ranks left by a grant (legacy "rangos a distribuir") get the same automatic
            // apply behaviour as the category/skill spinners above.
            addGrantDistributionRows(grants, categorySpinners, categorySpinnerGrantIndexes, distributions, apply);
            if (categorySpinners.isEmpty() && choiceRows.isEmpty() && distributions.isEmpty()) {
                apply.run();
            }
        }

        container.addView(header(getString(R.string.culture_languages)));
        final List<String> languages;
        try {
            languages = languageIds(character, race, culture);
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot list languages", exception);
            container.addView(label(getString(R.string.error_no_rules, String.valueOf(exception.getMessage()))));
            return;
        }
        addLanguageSpinners(character, race, culture, languages);
        if (languages.isEmpty()) {
            container.addView(label(getString(R.string.culture_no_languages)));
        }

        container.addView(header(getString(R.string.culture_hobbies)));
        addHobbies(character, culture);
    }

    private void applyAdolescence(CharacterPlayer character, Culture culture,
                                  List<TrainingCategoryGrant> grants, List<Spinner> categorySpinners,
                                  List<Integer> categorySpinnerGrantIndexes, List<ChoiceRow> choiceRows,
                                  List<GrantDistributionRow> distributions) {
        final Map<Integer, String> categories = new HashMap<>();
        for (int i = 0; i < grants.size(); i++) {
            final List<String> options = grants.get(i).getCategoryOptions();
            if (options == null || options.isEmpty()) {
                continue;
            }
            categories.put(i, options.get(0));
        }
        for (int i = 0; i < categorySpinners.size() && i < categorySpinnerGrantIndexes.size(); i++) {
            final Object selected = categorySpinners.get(i).getSelectedItem();
            if (selected != null) {
                categories.put(categorySpinnerGrantIndexes.get(i), selected.toString());
            }
        }
        final Map<Integer, List<String>> skills = new HashMap<>();
        final Map<Integer, List<String>> spellLists = new HashMap<>();
        for (final ChoiceRow row : choiceRows) {
            final int pos = row.spinner.getSelectedItemPosition();
            if (pos < 0 || pos >= row.optionIds.size()) {
                continue;
            }
            final String selected = row.optionIds.get(pos);
            final Map<Integer, List<String>> target = row.spellList ? spellLists : skills;
            target.computeIfAbsent(row.grantIndex, k -> new ArrayList<>()).add(selected);
        }
        try {
            character.applyCultureAdolescenceRanks(culture, categories,
                    skills.isEmpty() ? null : skills, collectDistributions(distributions, false),
                    spellLists.isEmpty() ? null : spellLists, collectDistributions(distributions, true));
            requireActivity().invalidateOptionsMenu();
            Toast.makeText(requireContext(), R.string.creation_applied, Toast.LENGTH_SHORT).show();
        } catch (Exception exception) {
            AppLog.error("Cannot apply adolescence ranks", exception);
            Toast.makeText(requireContext(), R.string.creation_error, Toast.LENGTH_SHORT).show();
        }
    }

    private void addLanguageSpinners(CharacterPlayer character, Race race, Culture culture,
                                     List<String> languages) {
        if (languages.isEmpty()) {
            return;
        }
        if (race != null && race.getOptionalRaceLanguages() != null) {
            for (int i = 0; i < race.getOptionalRaceLanguages().size(); i++) {
                final int slot = i;
                addLanguageRow(getString(R.string.culture_race_language, i + 1), languages,
                        character.getOptionalRaceLanguageAssignment(i),
                        selected -> character.assignOptionalRaceLanguage(slot, selected));
            }
        }
        if (culture.getOptionalLanguages() != null) {
            for (int i = 0; i < culture.getOptionalLanguages().size(); i++) {
                final int slot = i;
                addLanguageRow(getString(R.string.culture_culture_language, i + 1), languages,
                        character.getOptionalCultureLanguageAssignment(i),
                        selected -> character.assignOptionalCultureLanguage(slot, selected));
            }
        }
    }

    private void addLanguageRow(String title, List<String> languages, String current,
                                java.util.function.Consumer<String> assignment) {
        container.addView(label(title));
        final Spinner spinner = new Spinner(requireContext());
        final List<String> options = new ArrayList<>(languages);
        if (current != null && !options.contains(current)) {
            options.add(0, current);
        }
        spinner.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, options));
        if (current != null) {
            spinner.setSelection(options.indexOf(current));
        }
        container.addView(spinner);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                assignment.accept((String) spinner.getSelectedItem());
                requireActivity().invalidateOptionsMenu();
                Toast.makeText(requireContext(), R.string.creation_applied, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // Keep the last applied selection.
            }
        });
    }

    private void addHobbies(CharacterPlayer character, Culture culture) {
        final List<String> hobbies = culture.getHobbyIds();
        if (hobbies == null || hobbies.isEmpty()) {
            container.addView(label(getString(R.string.culture_no_hobbies)));
            return;
        }
        final int maxRanks = culture.getHobbyRanks() == null ? 0 : culture.getHobbyRanks();
        for (final String hobbyId : hobbies) {
            if ("listOfSpells".equals(hobbyId)) {
                addSpellListHobby(character, culture, maxRanks);
                continue;
            }
            final boolean spellList = isSpellList(hobbyId);
            final int current = spellList ? character.getHobbySpellListRank(hobbyId)
                    : character.getHobbySkillRank(hobbyId);
            final TextView value = label(getString(R.string.culture_hobby_rank,
                    resolveName(hobbyId, spellList), current));
            container.addView(value);
            final LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            final Button minus = new Button(requireContext());
            minus.setText(R.string.trainings_remove);
            final Button plus = new Button(requireContext());
            plus.setText(R.string.trainings_add);
            row.addView(minus);
            row.addView(plus);
            container.addView(row);
            minus.setOnClickListener(v -> {
                changeHobby(character, hobbyId, spellList, Math.max(0, current - 1));
                render();
            });
            plus.setOnClickListener(v -> {
                changeHobby(character, hobbyId, spellList, current + 1);
                render();
            });
            plus.setEnabled(character.getTotalHobbySkillRanks() < maxRanks);
            minus.setEnabled(current > 0);
        }
    }

    private void addSpellListHobby(CharacterPlayer character, Culture culture, int maxRanks) {
        container.addView(label(getString(R.string.culture_spell_hobby)));
        final List<String> allowed = new ArrayList<>();
        try {
            for (final com.softwaremagico.librodeesher.magic.MagicSpellList list : RulesCatalog.getInstance().getSpellLists()) {
                if (character.isHobbySpellListAllowed(list.getId())) {
                    allowed.add(list.getId());
                }
            }
        } catch (Exception exception) {
            AppLog.error("Cannot load spell list hobbies", exception);
        }
        if (allowed.isEmpty()) {
            container.addView(label(getString(R.string.trainings_no_distributable_options)));
            return;
        }
        final Spinner spinner = new Spinner(requireContext());
        spinner.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                displayNames(allowed, true)));
        container.addView(spinner);

        final TextView value = label("");
        container.addView(value);
        final LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        final Button minus = new Button(requireContext());
        minus.setText(R.string.trainings_remove);
        final Button plus = new Button(requireContext());
        plus.setText(R.string.trainings_add);
        row.addView(minus);
        row.addView(plus);
        container.addView(row);

        final Runnable refresh = () -> {
            final int pos = spinner.getSelectedItemPosition();
            if (pos < 0 || pos >= allowed.size()) {
                return;
            }
            final String selected = allowed.get(pos);
            final int current = character.getHobbySpellListRank(selected);
            value.setText(getString(R.string.culture_hobby_rank, resolveName(selected, true), current));
            minus.setEnabled(current > 0);
            plus.setEnabled(character.getTotalHobbySkillRanks() < maxRanks);
        };
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                refresh.run();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        minus.setOnClickListener(v -> {
            final int pos = spinner.getSelectedItemPosition();
            if (pos >= 0 && pos < allowed.size()) {
                final String selected = allowed.get(pos);
                changeHobby(character, selected, true, Math.max(0, character.getHobbySpellListRank(selected) - 1));
                refresh.run();
            }
        });
        plus.setOnClickListener(v -> {
            final int pos = spinner.getSelectedItemPosition();
            if (pos >= 0 && pos < allowed.size()) {
                final String selected = allowed.get(pos);
                changeHobby(character, selected, true, character.getHobbySpellListRank(selected) + 1);
                refresh.run();
            }
        });
        refresh.run();

        // Show already assigned spell-list hobby ranks for clarity.
        for (final Map.Entry<String, Integer> entry : character.getHobbySpellListRanks().entrySet()) {
            if (entry.getValue() == null || entry.getValue() <= 0) {
                continue;
            }
            container.addView(label(getString(R.string.culture_hobby_rank, resolveName(entry.getKey(), true), entry.getValue())));
        }
    }

    private void changeHobby(CharacterPlayer character, String hobbyId, boolean spellList, int ranks) {
        if (spellList) {
            character.setHobbySpellListRank(hobbyId, Math.max(0, ranks));
        } else {
            character.setHobbySkillRank(hobbyId, Math.max(0, ranks));
        }
        requireActivity().invalidateOptionsMenu();
    }

    private com.softwaremagico.librodeesher.Element resolve(String id, boolean spellList) {
        try {
            return spellList ? RulesCatalog.getInstance().getSpellList(id)
                    : RulesCatalog.getInstance().getSkill(id);
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot resolve hobby " + id, exception);
            return null;
        }
    }

    private boolean isSpellList(String id) {
        try {
            return RulesCatalog.getInstance().getSpellList(id) != null;
        } catch (InvalidXmlElementException exception) {
            return false;
        }
    }

    private List<String> languageIds(CharacterPlayer character, Race race, Culture culture) throws InvalidXmlElementException {
        final Set<String> ids = new LinkedHashSet<>();
        for (Race candidate : RulesCatalog.getInstance().getRaces()) {
            if (candidate.getRaceLanguages() != null) {
                for (RaceLanguage language : candidate.getRaceLanguages()) {
                    ids.add(language.getLanguageId());
                }
            }
            if (candidate.getBackgroundLanguages() != null) {
                for (RaceLanguage language : candidate.getBackgroundLanguages()) {
                    ids.add(language.getLanguageId());
                }
            }
        }
        if (culture.getLanguageMaxRanks() != null) {
            for (com.softwaremagico.librodeesher.culture.CultureLanguageRank rank : culture.getLanguageMaxRanks()) {
                ids.add(rank.getLanguageId());
            }
        }
        return new ArrayList<>(ids);
    }

    private void generateAll() {
        final CharacterPlayer character = CharacterManager.getInstance().getSelectedCharacter();
        if (character.getCultureId() == null) {
            return;
        }
        try {
            final Culture culture = character.getCulture();
            final List<TrainingCategoryGrant> grants = culture.getAdolescenceRanks();
            final Map<Integer, String> categories = new HashMap<>();
            final Map<Integer, List<String>> skills = new HashMap<>();
            final Map<Integer, List<String>> spellLists = new HashMap<>();
            if (grants != null) {
                for (int i = 0; i < grants.size(); i++) {
                    final TrainingCategoryGrant grant = grants.get(i);
                    if (grant.getCategoryOptions() != null && !grant.getCategoryOptions().isEmpty()) {
                        categories.put(i, grant.getCategoryOptions().get(0));
                    }
                    if (grant.getSkills() != null) {
                        for (int j = 0; j < grant.getSkills().size(); j++) {
                            final TrainingSkillGrant skill = grant.getSkills().get(j);
                            if (skill.getSkillOptions() != null && !skill.getSkillOptions().isEmpty()) {
                                skills.computeIfAbsent(i, key -> new ArrayList<>()).add(skill.getSkillOptions().get(0));
                            }
                        }
                    }
                    if (grant.getSpellLists() != null) {
                        for (int j = 0; j < grant.getSpellLists().size(); j++) {
                            final TrainingSpellListGrant list = grant.getSpellLists().get(j);
                            if (list.getSpellListOptions() != null && !list.getSpellListOptions().isEmpty()) {
                                spellLists.computeIfAbsent(i, key -> new ArrayList<>())
                                        .add(list.getSpellListOptions().get(0));
                            }
                        }
                    }
                }
            }
            character.applyCultureAdolescenceRanks(culture, categories, skills, null,
                    spellLists.isEmpty() ? null : spellLists, null);
            final List<String> languages = languageIds(character, character.getRace(), culture);
            int languageIndex = 0;
            final Race race = character.getRace();
            if (race != null && race.getOptionalRaceLanguages() != null && !languages.isEmpty()) {
                for (int i = 0; i < race.getOptionalRaceLanguages().size() && languageIndex < languages.size(); i++) {
                    if (character.getOptionalRaceLanguageAssignment(i) == null) {
                        character.assignOptionalRaceLanguage(i, languages.get(languageIndex++));
                    }
                }
            }
            if (culture.getOptionalLanguages() != null) {
                for (int i = 0; i < culture.getOptionalLanguages().size() && languageIndex < languages.size(); i++) {
                    if (character.getOptionalCultureLanguageAssignment(i) == null) {
                        character.assignOptionalCultureLanguage(i, languages.get(languageIndex++));
                    }
                }
            }
            final List<String> hobbies = culture.getHobbyIds();
            final int maxRanks = culture.getHobbyRanks() == null ? 0 : culture.getHobbyRanks();
            if (hobbies != null) {
                for (final String hobbyId : hobbies) {
                    changeHobby(character, hobbyId, isSpellList(hobbyId), maxRanks);
                }
            }
            requireActivity().invalidateOptionsMenu();
            render();
            Toast.makeText(requireContext(), R.string.creation_applied, Toast.LENGTH_SHORT).show();
        } catch (Exception exception) {
            AppLog.error("Cannot randomize culture", exception);
            Toast.makeText(requireContext(), R.string.creation_error, Toast.LENGTH_SHORT).show();
        }
    }

    private TextView header(String text) {
        final TextView header = new TextView(requireContext());
        header.setText(text);
        header.setPadding(0, 12, 0, 4);
        header.setAllCaps(true);
        return header;
    }

    private TextView label(String text) {
        final TextView label = new TextView(requireContext());
        label.setText(text);
        label.setPadding(0, 8, 0, 8);
        return label;
    }

    private List<String> displayNames(List<String> ids, boolean spellList) {
        final List<String> names = new ArrayList<>();
        for (final String id : ids) {
            names.add(resolveName(id, spellList));
        }
        return names;
    }

    private String resolveName(String id, boolean spellList) {
        try {
            if (!spellList) {
                final com.softwaremagico.librodeesher.skill.Skill skill = RulesCatalog.getInstance().getSkill(id);
                if (skill != null) {
                    return ElementAdapter.displayName(skill);
                }
                final com.softwaremagico.librodeesher.category.Category category = RulesCatalog.getInstance().getCategory(id);
                if (category != null) {
                    return ElementAdapter.displayName(category);
                }
            } else {
                final com.softwaremagico.librodeesher.magic.MagicSpellList list = RulesCatalog.getInstance().getSpellList(id);
                if (list != null) {
                    return ElementAdapter.displayName(list);
                }
            }
        } catch (Exception ignored) {
            // Fall back to raw id.
        }
        return id;
    }

    /** Adds the "rangos a distribuir" controls left over by each adolescence grant. */
    private void addGrantDistributionRows(List<TrainingCategoryGrant> grants, List<Spinner> categorySpinners,
                                          List<Integer> categorySpinnerGrantIndexes,
                                          List<GrantDistributionRow> distributions, Runnable apply) {
        final CharacterPlayer character = CharacterManager.getInstance().getSelectedCharacter();
        for (int i = 0; i < grants.size(); i++) {
            final TrainingCategoryGrant grant = grants.get(i);
            final int remainingSkillRanks = remainingFreeRanks(grant, false);
            final int remainingSpellRanks = remainingFreeRanks(grant, true);
            if (remainingSkillRanks <= 0 && remainingSpellRanks <= 0) {
                continue;
            }
            final Spinner categorySpinner = findCategorySpinner(i, categorySpinners, categorySpinnerGrantIndexes);
            final boolean hasSpellListGrants = grant.getSpellLists() != null && !grant.getSpellLists().isEmpty();
            final boolean spellCategory = isSpellListCategory(grant);
            if (remainingSpellRanks > 0 && (hasSpellListGrants || spellCategory)) {
                addDistributionBlock(character, i, true, remainingSpellRanks, grant, null,
                        distributions, null, apply);
            } else if (remainingSkillRanks > 0) {
                addDistributionBlock(character, i, false, remainingSkillRanks, grant,
                        selectedCategoryId(grant, categorySpinner), distributions, categorySpinner, apply);
            }
        }
    }

    private Spinner findCategorySpinner(int grantIndex, List<Spinner> spinners, List<Integer> grantIndexes) {
        for (int i = 0; i < grantIndexes.size() && i < spinners.size(); i++) {
            if (grantIndexes.get(i) == grantIndex) {
                return spinners.get(i);
            }
        }
        return null;
    }

    private boolean isSpellListCategory(TrainingCategoryGrant grant) {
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
            for (final TrainingSpellListGrant nested : grant.getSpellLists()) {
                namedRanks += nested.getRanksToDistribute() == null ? 0 : nested.getRanksToDistribute();
            }
        } else {
            if (grant.getSkills() == null) {
                return Math.max(0, grant.getRanksToDistribute() == null ? 0 : grant.getRanksToDistribute());
            }
            for (final TrainingSkillGrant nested : grant.getSkills()) {
                namedRanks += nested.getRanksToDistribute() == null ? 0 : nested.getRanksToDistribute();
            }
        }
        final int total = grant.getRanksToDistribute() == null ? 0 : grant.getRanksToDistribute();
        return Math.max(0, total - namedRanks);
    }

    private String selectedCategoryId(TrainingCategoryGrant grant, Spinner categorySpinner) {
        final List<String> options = grant.getCategoryOptions();
        if (options == null || options.isEmpty()) {
            return null;
        }
        if (categorySpinner != null) {
            final int position = categorySpinner.getSelectedItemPosition();
            if (position >= 0 && position < options.size()) {
                return options.get(position);
            }
        }
        return options.get(0);
    }

    private void addDistributionBlock(CharacterPlayer character, int grantIndex, boolean spellListBlock,
                                      int remainingRanks, TrainingCategoryGrant grant, String categoryId,
                                      List<GrantDistributionRow> distributions, Spinner categorySpinner,
                                      Runnable apply) {
        container.addView(label(getString(spellListBlock ? R.string.trainings_distribute_spell_lists
                : R.string.trainings_distribute_skills, remainingRanks)));
        final List<String> named = namedIds(grant, spellListBlock);
        final int maxSkills = grant.getMaxSkills() == null ? Integer.MAX_VALUE : grant.getMaxSkills();
        final int minSkills = grant.getMinSkills() == null ? 0 : grant.getMinSkills();
        final int maxAdditional = Math.max(0, maxSkills == Integer.MAX_VALUE ? Integer.MAX_VALUE : maxSkills - named.size());
        final int minAdditional = Math.max(0, minSkills - named.size());
        if (maxAdditional == 0) {
            container.addView(label(getString(R.string.trainings_no_distributable_options)));
            return;
        }
        final LinearLayout rowsContainer = new LinearLayout(requireContext());
        rowsContainer.setOrientation(LinearLayout.VERTICAL);
        container.addView(rowsContainer);
        final List<String> optionIds = new ArrayList<>();
        final List<Spinner> optionSpinners = new ArrayList<>();
        final List<Spinner> rankSpinners = new ArrayList<>();

        final Runnable rebuild = () -> {
            rowsContainer.removeAllViews();
            optionIds.clear();
            optionSpinners.clear();
            rankSpinners.clear();
            final List<String> available = spellListBlock ? spellListOptionIds(character, grant)
                    : skillOptionIds(character, grant, categoryId);
            for (final String id : available) {
                if (!optionIds.contains(id)) {
                    optionIds.add(id);
                }
            }
            if (optionIds.isEmpty()) {
                rowsContainer.addView(label(getString(R.string.trainings_no_distributable_options)));
                return;
            }
            int rows = Math.max(minAdditional, 1);
            rows = Math.min(rows, optionIds.size());
            rows = Math.max(rows, Math.min(remainingRanks, optionIds.size()));
            rows = Math.min(rows, maxAdditional);
            if (rows <= 0) {
                rows = Math.min(1, optionIds.size());
            }
            final int[] defaults = new int[rows];
            int left = remainingRanks;
            for (int row = 0; row < rows; row++) {
                int value = left / (rows - row);
                if (value == 0 && left > 0) {
                    value = 1;
                }
                value = Math.min(value, left);
                defaults[row] = value;
                left -= value;
            }
            if (left > 0) {
                defaults[0] += left;
            }
            for (int row = 0; row < rows; row++) {
                final LinearLayout rowView = new LinearLayout(requireContext());
                rowView.setOrientation(LinearLayout.HORIZONTAL);
                final Spinner optionSpinner = new Spinner(requireContext());
                final List<String> names = new ArrayList<>();
                for (final String id : optionIds) {
                    names.add(resolveName(id, spellListBlock));
                }
                optionSpinner.setAdapter(new ArrayAdapter<>(requireContext(),
                        android.R.layout.simple_spinner_dropdown_item, names));
                optionSpinner.setSelection(row % names.size());
                final Spinner rankSpinner = new Spinner(requireContext());
                final List<Integer> ranks = new ArrayList<>();
                for (int rank = 0; rank <= remainingRanks; rank++) {
                    ranks.add(rank);
                }
                rankSpinner.setAdapter(new ArrayAdapter<>(requireContext(),
                        android.R.layout.simple_spinner_dropdown_item, ranks));
                rankSpinner.setSelection(Math.min(defaults[row], remainingRanks));
                rowView.addView(optionSpinner, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 2f));
                rowView.addView(rankSpinner, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                rowsContainer.addView(rowView);
                optionSpinners.add(optionSpinner);
                rankSpinners.add(rankSpinner);
            }
        };
        rebuild.run();
        if (categorySpinner != null && !spellListBlock) {
            final AdapterView.OnItemSelectedListener previous = categorySpinner.getOnItemSelectedListener();
            categorySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    if (previous != null) {
                        previous.onItemSelected(parent, view, position, id);
                    }
                    rebuild.run();
                    apply.run();
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {
                    if (previous != null) {
                        previous.onNothingSelected(parent);
                    }
                }
            });
        }
        distributions.add(new GrantDistributionRow(grantIndex, spellListBlock, optionIds,
                optionSpinners, rankSpinners));
    }

    private List<String> namedIds(TrainingCategoryGrant grant, boolean spellListBlock) {
        final List<String> named = new ArrayList<>();
        if (spellListBlock) {
            if (grant.getSpellLists() != null) {
                for (final TrainingSpellListGrant nested : grant.getSpellLists()) {
                    if (!nested.isChoice() && nested.getSpellListOptions() != null
                            && !nested.getSpellListOptions().isEmpty()) {
                        named.add(nested.getSpellListOptions().get(0));
                    }
                }
            }
        } else if (grant.getSkills() != null) {
            for (final TrainingSkillGrant nested : grant.getSkills()) {
                if (!nested.isChoice() && nested.getSkillOptions() != null
                        && !nested.getSkillOptions().isEmpty()) {
                    named.add(nested.getSkillOptions().get(0));
                }
            }
        }
        return named;
    }

    private List<String> skillOptionIds(CharacterPlayer character, TrainingCategoryGrant grant, String categoryId) {
        final List<String> ids = new ArrayList<>();
        try {
            final List<String> categories = new ArrayList<>();
            if (categoryId != null) {
                categories.addAll(character.expandCategoryWildcards(List.of(categoryId)));
            } else if (grant.getCategoryOptions() != null) {
                categories.addAll(character.expandCategoryWildcards(grant.getCategoryOptions()));
            }
            for (final String expanded : categories) {
                final com.softwaremagico.librodeesher.category.Category category =
                        RulesCatalog.getInstance().getCategory(expanded);
                if (category == null) {
                    continue;
                }
                if (category.hasDynamicSkills()) {
                    for (final com.softwaremagico.librodeesher.weapon.Weapon weapon
                            : RulesCatalog.getInstance().getWeapons()) {
                        if (expanded.equals(weapon.getCategoryId())) {
                            ids.add(weapon.getId());
                        }
                    }
                } else if (category.getSkills() != null) {
                    ids.addAll(category.getSkills());
                }
            }
        } catch (Exception exception) {
            AppLog.error("Cannot resolve adolescence distribution skills", exception);
        }
        ids.removeAll(namedIds(grant, false));
        return ids;
    }

    private List<String> spellListOptionIds(CharacterPlayer character, TrainingCategoryGrant grant) {
        final List<String> ids = new ArrayList<>();
        if (grant.getSpellLists() != null) {
            for (final TrainingSpellListGrant nested : grant.getSpellLists()) {
                if (nested.getSpellListOptions() != null) {
                    ids.addAll(nested.getSpellListOptions());
                }
            }
        }
        if (ids.isEmpty() && grant.getCategoryOptions() != null) {
            try {
                for (final String categoryId : grant.getCategoryOptions()) {
                    final com.softwaremagico.librodeesher.magic.MagicListType type =
                            com.softwaremagico.librodeesher.magic.MagicListType.fromCategoryId(categoryId);
                    if (type == null) {
                        continue;
                    }
                    for (final com.softwaremagico.librodeesher.magic.MagicSpellList list
                            : RulesCatalog.getInstance().getSpellLists()) {
                        if (character.classifySpellList(list.getId()) == type) {
                            ids.add(list.getId());
                        }
                    }
                }
            } catch (Exception exception) {
                AppLog.error("Cannot resolve adolescence distribution spell lists", exception);
            }
        }
        ids.removeAll(namedIds(grant, true));
        return ids;
    }

    private Map<Integer, Map<String, Integer>> collectDistributions(List<GrantDistributionRow> rows,
                                                                    boolean spellListBlock) {
        final Map<Integer, Map<String, Integer>> result = new HashMap<>();
        for (final GrantDistributionRow row : rows) {
            if (row.spellListBlock != spellListBlock) {
                continue;
            }
            final Map<String, Integer> ranks = result.computeIfAbsent(row.grantIndex, key -> new HashMap<>());
            for (int i = 0; i < row.optionSpinners.size() && i < row.rankSpinners.size(); i++) {
                final int optionPosition = row.optionSpinners.get(i).getSelectedItemPosition();
                final Integer selectedRanks = (Integer) row.rankSpinners.get(i).getSelectedItem();
                if (selectedRanks == null || selectedRanks <= 0 || optionPosition < 0
                        || optionPosition >= row.optionIds.size()) {
                    continue;
                }
                final String id = row.optionIds.get(optionPosition);
                ranks.put(id, ranks.getOrDefault(id, 0) + selectedRanks);
            }
            if (ranks.isEmpty()) {
                result.remove(row.grantIndex);
            }
        }
        return result.isEmpty() ? null : result;
    }

    private static final class GrantDistributionRow {
        private final int grantIndex;
        private final boolean spellListBlock;
        private final List<String> optionIds;
        private final List<Spinner> optionSpinners;
        private final List<Spinner> rankSpinners;

        private GrantDistributionRow(int grantIndex, boolean spellListBlock, List<String> optionIds,
                                     List<Spinner> optionSpinners, List<Spinner> rankSpinners) {
            this.grantIndex = grantIndex;
            this.spellListBlock = spellListBlock;
            this.optionIds = optionIds;
            this.optionSpinners = optionSpinners;
            this.rankSpinners = rankSpinners;
        }
    }

    private static final class ChoiceRow {
        private final int grantIndex;
        private final int subIndex;
        private final boolean spellList;
        private final List<String> optionIds;
        private final Spinner spinner;

        private ChoiceRow(int grantIndex, int subIndex, boolean spellList, List<String> optionIds, Spinner spinner) {
            this.grantIndex = grantIndex;
            this.subIndex = subIndex;
            this.spellList = spellList;
            this.optionIds = optionIds;
            this.spinner = spinner;
        }
    }
}
