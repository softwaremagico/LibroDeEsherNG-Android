package com.softwaremagico.librodeesher.android.ui.history;

import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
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
import com.softwaremagico.librodeesher.android.ui.components.ChoiceDialogs;
import com.softwaremagico.librodeesher.android.ui.components.ElementAdapter;
import com.softwaremagico.librodeesher.background.Background;
import com.softwaremagico.librodeesher.category.Category;
import com.softwaremagico.librodeesher.character.CharacterPlayer;
import com.softwaremagico.librodeesher.characteristic.CharacteristicAbbreviation;
import com.softwaremagico.librodeesher.characteristic.CharacteristicRoll;
import com.softwaremagico.librodeesher.dice.Roll;
import com.softwaremagico.librodeesher.language.TranslatedText;
import com.softwaremagico.librodeesher.equipment.MagicObject;
import com.softwaremagico.librodeesher.exceptions.InvalidXmlElementException;
import com.softwaremagico.librodeesher.rules.RulesCatalog;
import com.softwaremagico.librodeesher.skill.Skill;

import java.util.ArrayList;
import java.util.List;

/** Editable background: history points, languages, characteristic rolls and magic items. */
public class HistoryFragment extends Fragment {

    private TextView emptyText;
    private LinearLayout container;
    private boolean showAllSkills;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_history, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        emptyText = view.findViewById(R.id.history_empty);
        container = view.findViewById(R.id.history_container);
        final View randomButton = view.findViewById(R.id.history_random);
        final CheckBox showAll = view.findViewById(R.id.history_show_all);
        randomButton.setOnClickListener(v -> generateRandom());
        showAll.setOnCheckedChangeListener((button, checked) -> {
            showAllSkills = checked;
            render();
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        // History point, language and magic-item actions rerender after mutating the character.
        requireActivity().invalidateOptionsMenu();
        container.removeAllViews();
        final CharacterPlayer character = CharacterManager.getInstance().getSelectedCharacter();
        if (character.getRaceId() == null || character.getLevel() == 0) {
            emptyText.setVisibility(View.VISIBLE);
            container.setVisibility(View.GONE);
            return;
        }
        emptyText.setVisibility(View.GONE);
        container.setVisibility(View.VISIBLE);

        final Background background = character.getBackground();
        container.addView(header(getString(R.string.history_points_header)));
        addRow(getString(R.string.history_points_spent), String.valueOf(background.getSpentBackgroundPoints()));
        try {
            addRow(getString(R.string.history_points_remaining),
                    String.valueOf(character.getRemainingBackgroundPoints()));
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot render background points", exception);
        }

        addSkillSection(character, background);
        addCategorySection(character, background);
        addLanguageSection(character, background);
        addCharacteristicSection(character);
        addMagicItemsSection(character);
        addHistoryText(character);
    }

    private void addSkillSection(CharacterPlayer character, Background background) {
        container.addView(header(getString(R.string.history_skills_header)));
        for (final String skillId : background.getSkillIds()) {
            final View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_stat, container, false);
            ((TextView) row.findViewById(R.id.item_stat_name)).setText(elementName(skillId, true));
            ((TextView) row.findViewById(R.id.item_stat_value))
                    .setText(getString(R.string.history_bonus, background.getSkillBonus(skillId)));
            final Button remove = new Button(requireContext());
            remove.setText(R.string.trainings_remove);
            remove.setOnClickListener(v -> {
                background.setSkillPoint(skillId, false);
                render();
            });
            ((LinearLayout) row).addView(remove);
            container.addView(row);
        }
        final Button add = new Button(requireContext());
        add.setText(R.string.history_add_skill);
        add.setOnClickListener(v -> {
            final List<String> ids = new ArrayList<>();
            final List<String> names = new ArrayList<>();
            try {
                for (final Skill skill : RulesCatalog.getInstance().getSkills()) {
                    if (!showAllSkills && !background.isSkillPointSelected(skill.getId())) {
                        continue;
                    }
                    if (character.isSkillEnabled(skill)) {
                        ids.add(skill.getId());
                        names.add(ElementAdapter.displayName(skill));
                    }
                }
            } catch (InvalidXmlElementException exception) {
                AppLog.error("Cannot list history skills", exception);
            }
            if (ids.isEmpty()) {
                Toast.makeText(requireContext(), R.string.history_no_options, Toast.LENGTH_SHORT).show();
                return;
            }
            ChoiceDialogs.selectOne(requireContext(), getString(R.string.history_add_skill), names,
                    selected -> {
                        background.setSkillPoint(ids.get(names.indexOf(selected)), true);
                        render();
                    });
        });
        container.addView(add);
    }

    private void addCategorySection(CharacterPlayer character, Background background) {
        container.addView(header(getString(R.string.history_categories_header)));
        for (final String categoryId : background.getCategoryIds()) {
            final View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_stat, container, false);
            ((TextView) row.findViewById(R.id.item_stat_name)).setText(elementName(categoryId, false));
            ((TextView) row.findViewById(R.id.item_stat_value))
                    .setText(getString(R.string.history_bonus, background.getCategoryBonus(categoryId)));
            final Button remove = new Button(requireContext());
            remove.setText(R.string.trainings_remove);
            remove.setOnClickListener(v -> {
                background.setCategoryPoint(categoryId, false);
                render();
            });
            ((LinearLayout) row).addView(remove);
            container.addView(row);
        }
        final Button add = new Button(requireContext());
        add.setText(R.string.history_add_category);
        add.setOnClickListener(v -> {
            final List<String> ids = new ArrayList<>();
            final List<String> names = new ArrayList<>();
            try {
                for (final Category category : RulesCatalog.getInstance().getCategories()) {
                    if (!showAllSkills && !background.isCategoryPointSelected(category.getId())) {
                        continue;
                    }
                    if (character.isCategoryEnabledByOptions(category)) {
                        ids.add(category.getId());
                        names.add(ElementAdapter.displayName(category));
                    }
                }
            } catch (InvalidXmlElementException exception) {
                AppLog.error("Cannot list history categories", exception);
            }
            if (ids.isEmpty()) {
                Toast.makeText(requireContext(), R.string.history_no_options, Toast.LENGTH_SHORT).show();
                return;
            }
            ChoiceDialogs.selectOne(requireContext(), getString(R.string.history_add_category), names,
                    selected -> {
                        background.setCategoryPoint(ids.get(names.indexOf(selected)), true);
                        render();
                    });
        });
        container.addView(add);
    }

    private void addLanguageSection(CharacterPlayer character, Background background) {
        container.addView(header(getString(R.string.history_languages_header)));
        addOptionalBackgroundLanguageSlots(character);
        // The legacy panel offers one line per "Hablar"/"Escribir" language skill, so history
        // points can be split independently between speaking and writing.
        for (final String skillId : languageSkillIds(character, background)) {
            final boolean speaking = skillId.startsWith("hablar");
            final String languageId = languageIdOf(skillId);
            final Skill skill;
            final int maximum;
            try {
                skill = RulesCatalog.getInstance().getSkill(skillId);
                maximum = speaking ? character.getLanguageMaxSpeakingRanks(languageId)
                        : character.getLanguageMaxWritingRanks(languageId);
            } catch (InvalidXmlElementException exception) {
                AppLog.error("Cannot resolve language skill " + skillId, exception);
                continue;
            }
            if (skill == null) {
                continue;
            }
            final int current = character.getBackgroundLanguageSkillRank(skillId);
            final View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_stat, container, false);
            ((TextView) row.findViewById(R.id.item_stat_name)).setText(ElementAdapter.displayName(skill));
            ((TextView) row.findViewById(R.id.item_stat_value))
                    .setText(getString(R.string.history_language_count, current, maximum));
            final Button remove = new Button(requireContext());
            remove.setText("−");
            remove.setContentDescription(getString(R.string.history_remove_language_rank));
            remove.setMinWidth(0);
            remove.setMinimumWidth(0);
            remove.setEnabled(current > 0);
            remove.setOnClickListener(v -> {
                setLanguageSkillRank(character, skillId, Math.max(0, current - 1));
                render();
            });
            final Button add = new Button(requireContext());
            add.setText("+");
            add.setContentDescription(getString(R.string.history_add_language_rank));
            add.setMinWidth(0);
            add.setMinimumWidth(0);
            add.setEnabled(current < maximum && canAddLanguageRank(character));
            add.setOnClickListener(v -> {
                if (!canAddLanguageRank(character)) {
                    Toast.makeText(requireContext(), R.string.history_no_options, Toast.LENGTH_SHORT).show();
                    return;
                }
                setLanguageSkillRank(character, skillId, current + 1);
                render();
            });
            final LinearLayout rowLayout = (LinearLayout) row;
            rowLayout.addView(remove);
            rowLayout.addView(add);
            container.addView(row);
        }
    }

    private boolean hasBackgroundPoint(CharacterPlayer character) {
        try {
            return character.getRemainingBackgroundPoints() > 0;
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot check background points", exception);
            return false;
        }
    }

    private boolean canAddLanguageRank(CharacterPlayer character) {
        return hasBackgroundPoint(character)
                || character.getBackground().getLanguagesTotalRanksAdded() % 20 != 0;
    }

    private List<String> languageSkillIds(CharacterPlayer character, Background background) {
        final List<String> ids = new ArrayList<>();
        for (final String languageId : languageIds(character)) {
            for (final String skillId : List.of("hablar" + capitalize(languageId),
                    "escribir" + capitalize(languageId))) {
                try {
                    if (RulesCatalog.getInstance().getSkill(skillId) != null && !ids.contains(skillId)) {
                        ids.add(skillId);
                    }
                } catch (InvalidXmlElementException exception) {
                    // Not every language has both skills in every module set.
                }
            }
        }
        // Saved games key ranks by the skill's Spanish name; show those lines too.
        try {
            for (final com.softwaremagico.librodeesher.skill.Skill skill
                    : RulesCatalog.getInstance().getSkills()) {
                final String name = skill.getName() == null ? null : skill.getName().getSpanish();
                if (name != null && background.getHistoryLanguageRank(name) > 0
                        && (skill.getId().startsWith("hablar") || skill.getId().startsWith("escribir"))
                        && !ids.contains(skill.getId())) {
                    ids.add(skill.getId());
                }
            }
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot list saved language skills", exception);
        }
        return ids;
    }

    private String capitalize(String languageId) {
        return Character.toUpperCase(languageId.charAt(0)) + languageId.substring(1);
    }

    private String languageIdOf(String skillId) {
        final String withoutPrefix = skillId.startsWith("hablar") ? skillId.substring(6)
                : skillId.substring(8);
        return Character.toLowerCase(withoutPrefix.charAt(0)) + withoutPrefix.substring(1);
    }

    private void setLanguageSkillRank(CharacterPlayer character, String skillId, int ranks) {
        try {
            character.setBackgroundLanguageSkillRank(skillId, ranks);
        } catch (Exception exception) {
            AppLog.error("Cannot set background language skill rank", exception);
            Toast.makeText(requireContext(), R.string.creation_error, Toast.LENGTH_SHORT).show();
        }
    }

    private List<String> languageIds(CharacterPlayer character) {
        final List<String> languages = new ArrayList<>();
        try {
            if (character.getRace() != null) {
                for (final com.softwaremagico.librodeesher.race.RaceLanguage language
                        : character.getRace().getRaceLanguages()) {
                    if (!languages.contains(language.getLanguageId())) {
                        languages.add(language.getLanguageId());
                    }
                }
                for (final com.softwaremagico.librodeesher.race.RaceLanguage language
                        : character.getRace().getBackgroundLanguages()) {
                    if (!languages.contains(language.getLanguageId())) {
                        languages.add(language.getLanguageId());
                    }
                }
            }
            if (character.getCulture() != null && character.getCulture().getLanguageMaxRanks() != null) {
                for (final com.softwaremagico.librodeesher.culture.CultureLanguageRank language
                        : character.getCulture().getLanguageMaxRanks()) {
                    if (!languages.contains(language.getLanguageId())) {
                        languages.add(language.getLanguageId());
                    }
                }
            }
            for (final com.softwaremagico.librodeesher.race.Race race : RulesCatalog.getInstance().getRaces()) {
                if (race.getRaceLanguages() != null) {
                    for (final com.softwaremagico.librodeesher.race.RaceLanguage language : race.getRaceLanguages()) {
                        if (!languages.contains(language.getLanguageId())) {
                            languages.add(language.getLanguageId());
                        }
                    }
                }
            }
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot list languages", exception);
        }
        return languages;
    }

    private void addOptionalBackgroundLanguageSlots(CharacterPlayer character) {
        try {
            final com.softwaremagico.librodeesher.race.Race race = character.getRace();
            if (race == null || race.getOptionalBackgroundLanguages() == null || race.getOptionalBackgroundLanguages().isEmpty()) {
                return;
            }
            final List<com.softwaremagico.librodeesher.language.LanguageSlot> slots = race.getOptionalBackgroundLanguages();
            container.addView(label(getString(R.string.history_optional_background_languages)));
            for (int i = 0; i < slots.size(); i++) {
                final int slotIndex = i;
                final com.softwaremagico.librodeesher.language.LanguageSlot slot = slots.get(i);
                final String current = character.getOptionalBackgroundLanguageAssignment(slotIndex);
                final List<String> options = languageIds(character);
                final Spinner spinner = new Spinner(requireContext());
                final List<String> display = new ArrayList<>();
                display.add(getString(R.string.history_optional_language_none));
                display.addAll(options);
                spinner.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, display));
                if (current != null && options.contains(current)) {
                    spinner.setSelection(options.indexOf(current) + 1);
                }
                container.addView(label(getString(R.string.history_optional_language_slot, slotIndex + 1,
                        slot.getStartingSpeakingRanks() == null ? 0 : slot.getStartingSpeakingRanks(),
                        slot.getStartingWritingRanks() == null ? 0 : slot.getStartingWritingRanks())));
                container.addView(spinner);
                spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                        if (position <= 0) {
                            return;
                        }
                        final String selected = options.get(position - 1);
                        if (selected.equals(character.getOptionalBackgroundLanguageAssignment(slotIndex))) {
                            return;
                        }
                        character.assignOptionalBackgroundLanguage(slotIndex, selected);
                        Toast.makeText(requireContext(), R.string.creation_applied, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                    }
                });
            }
        } catch (Exception exception) {
            AppLog.error("Cannot render optional background languages", exception);
        }
    }

    private void addCharacteristicSection(CharacterPlayer character) {
        container.addView(header(getString(R.string.history_characteristics_header)));
        for (final CharacteristicRoll roll : character.getBackground().getCharacteristicUpdates()) {
            addRow(roll.getCharacteristicAbbreviation().getCode(),
                    getString(R.string.history_roll, roll.getCharacteristicTemporalValue(),
                            roll.getCharacteristicPotentialValue()));
        }
        for (final CharacteristicAbbreviation abbreviation : CharacteristicAbbreviation.values()) {
            final Button upgrade = new Button(requireContext());
            upgrade.setText(getString(R.string.history_up_characteristic, abbreviation.getCode()));
            upgrade.setOnClickListener(v -> {
                character.applyBackgroundCharacteristicUpdate(abbreviation, new Roll());
                render();
            });
            container.addView(upgrade);
        }
    }

    private void addMagicItemsSection(CharacterPlayer character) {
        container.addView(header(getString(R.string.history_magic_items_header)));
        for (final MagicObject item : character.getAllMagicItems()) {
            final View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_stat, container, false);
            ((TextView) row.findViewById(R.id.item_stat_name))
                    .setText(item.getName() == null ? "" : item.getName().getTranslatedText());
            ((TextView) row.findViewById(R.id.item_stat_value))
                    .setText(item.getDescription() == null ? "" : item.getDescription().getTranslatedText());
            final Button remove = new Button(requireContext());
            remove.setText(R.string.trainings_remove);
            remove.setOnClickListener(v -> {
                character.removeMagicItem(item);
                render();
            });
            ((LinearLayout) row).addView(remove);
            container.addView(row);
        }
        final Button add = new Button(requireContext());
        add.setText(R.string.history_add_magic_item);
        add.setOnClickListener(v -> showMagicItemDialog(character));
        container.addView(add);
    }

    private void showMagicItemDialog(CharacterPlayer character) {
        final EditText name = new EditText(requireContext());
        name.setHint(R.string.equipment_name);
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        final EditText description = new EditText(requireContext());
        description.setHint(R.string.equipment_description);
        final LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.addView(name);
        layout.addView(description);
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.history_add_magic_item)
                .setView(layout)
                .setPositiveButton(R.string.accept, (dialog, which) -> {
                    final MagicObject item = new MagicObject();
                    item.setName(new TranslatedText(
                            name.getText().toString(), name.getText().toString()));
                    item.setDescription(new TranslatedText(
                            description.getText().toString(), description.getText().toString()));
                    character.addMagicItem(item);
                    render();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void addHistoryText(CharacterPlayer character) {
        container.addView(header(getString(R.string.history_text_header)));
        final EditText text = new EditText(requireContext());
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        text.setText(character.getHistoryText());
        // No "Aceptar" button: the history is stored as the user types. The hidden button is kept
        // as a compatibility hook for UI tests that exercise the same save path.
        final Button apply = requireView().findViewById(R.id.history_apply);
        apply.setOnClickListener(v -> {
            character.setHistoryText(text.getText().toString());
            requireActivity().invalidateOptionsMenu();
            Toast.makeText(requireContext(), R.string.creation_applied, Toast.LENGTH_SHORT).show();
        });
        text.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // Nothing to do.
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                // Nothing to do.
            }

            @Override
            public void afterTextChanged(Editable s) {
                apply.performClick();
            }
        });
        container.addView(text);
    }

    private void generateRandom() {
        final CharacterPlayer character = CharacterManager.getInstance().getSelectedCharacter();
        final Background background = character.getBackground();
        try {
            int remaining = character.getRemainingBackgroundPoints();
            for (final Skill skill : RulesCatalog.getInstance().getSkills()) {
                if (remaining <= 0) {
                    break;
                }
                if (character.isSkillEnabled(skill) && !background.isSkillPointSelected(skill.getId())) {
                    background.setSkillPoint(skill.getId(), true);
                    remaining--;
                }
            }
            final List<String> languageSkills = languageSkillIds(character, background);
            if (!languageSkills.isEmpty() && character.getRemainingBackgroundPoints() > 0) {
                final String skillId = languageSkills.get((int) (Math.random() * languageSkills.size()));
                setLanguageSkillRank(character, skillId,
                        character.getBackgroundLanguageSkillRank(skillId) + 1);
            }
            if (character.getRemainingBackgroundPoints() > 0) {
                final CharacteristicAbbreviation[] values = CharacteristicAbbreviation.values();
                character.applyBackgroundCharacteristicUpdate(values[(int) (Math.random() * values.length)], new Roll());
            }
            render();
            Toast.makeText(requireContext(), R.string.creation_applied, Toast.LENGTH_SHORT).show();
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot randomize background", exception);
            Toast.makeText(requireContext(), R.string.creation_error, Toast.LENGTH_SHORT).show();
        }
    }

    private String elementName(String id, boolean skill) {
        try {
            if (skill) {
                final Skill resolved = RulesCatalog.getInstance().getSkill(id);
                if (resolved != null) {
                    return ElementAdapter.displayName(resolved);
                }
            } else {
                final Category resolved = RulesCatalog.getInstance().getCategory(id);
                if (resolved != null) {
                    return ElementAdapter.displayName(resolved);
                }
            }
        } catch (InvalidXmlElementException exception) {
            AppLog.error("Cannot resolve element " + id, exception);
        }
        return id;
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

    private void addRow(String name, String value) {
        final View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_stat, container, false);
        ((TextView) row.findViewById(R.id.item_stat_name)).setText(name);
        ((TextView) row.findViewById(R.id.item_stat_value)).setText(value);
        container.addView(row);
    }
}
