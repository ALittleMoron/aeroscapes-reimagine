package io.github.alittlemorecraft.held_models.client;

import com.mojang.blaze3d.platform.Lighting;
import io.github.alittlemorecraft.held_models.HeldModelsConfig;
import io.github.alittlemorecraft.held_models.HeldModelsConfig.Category;
import io.github.alittlemorecraft.held_models.HeldModelsConfig.Choice;
import io.github.alittlemorecraft.held_models.HeldModelsConfig.Preferences;
import io.github.alittlemorecraft.held_models.ItemModelResources;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PopupScreen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import org.jetbrains.annotations.Nullable;

public final class HeldModelsConfigScreen extends Screen {
  private static final int TEXT = 0xffffff;
  private static final int SECONDARY = 0xbfcbd0;
  private static final int GAP = 6;
  private static final int BUTTON_HEIGHT = 20;
  private static final int FOOTER_BUTTON_Y = 28;
  private static final Component ENABLE_ALL = text("enable_all");
  private static final Component DISABLE_ALL = text("disable_all");
  private static final Component ITEMS = text("items");

  private final Screen parent;
  private final BooleanSupplier masterEnabled;
  private final Preferences original;
  private Preferences draft;
  private SettingsList<CategoryRow> categories;
  private Button undoButton;
  private @Nullable Undo undo;
  private @Nullable Component saveError;
  private @Nullable Category focusCategory;

  private HeldModelsConfigScreen(Screen parent, BooleanSupplier masterEnabled) {
    super(text("title"));
    this.parent = parent;
    this.masterEnabled = masterEnabled;
    original = HeldModelsConfig.preferences();
    draft = original;
  }

  public static void register(ModContainer container, BooleanSupplier masterEnabled) {
    container.registerExtensionPoint(
        IConfigScreenFactory.class,
        (owner, parent) -> new HeldModelsConfigScreen(parent, masterEnabled));
  }

  @Override
  protected void init() {
    double scroll = categories == null ? 0 : categories.getScrollAmount();
    int rowWidth = contentWidth(width);
    int actionWidth =
        Math.max(
            70,
            Math.max(font.width(ENABLE_ALL), Math.max(font.width(DISABLE_ALL), font.width(ITEMS)))
                + 16);
    int labelWidth =
        Arrays.stream(Category.values())
            .mapToInt(category -> font.width(categoryName(category)))
            .max()
            .orElse(0);
    boolean compact = labelWidth + 3 * actionWidth + 3 * GAP > rowWidth;
    categories =
        addRenderableWidget(
            new SettingsList<>(client(), width, rowWidth, 40, listBottom(), compact ? 40 : 34));
    for (var category : Category.values())
      categories.append(new CategoryRow(category, actionWidth, compact));
    categories.setScrollAmount(scroll);

    Component undoLabel = text("undo");
    int undoWidth = Math.max(64, font.width(undoLabel) + 16);
    undoButton =
        addRenderableWidget(
            Button.builder(undoLabel, button -> undoBulk())
                .bounds((width + rowWidth) / 2 - undoWidth, 5, undoWidth, BUTTON_HEIGHT)
                .createNarration(
                    message ->
                        undo == null
                            ? message.get()
                            : text("undo_narration", categoryName(undo.category())))
                .build());
    updateUndoButton();

    int footerWidth = (rowWidth - 2 * GAP) / 3;
    int x = (width - 3 * footerWidth - 2 * GAP) / 2;
    int y = height - FOOTER_BUTTON_Y;
    addRenderableWidget(
        Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
            .bounds(x, y, footerWidth, BUTTON_HEIGHT)
            .build());
    addRenderableWidget(
        Button.builder(text("reset"), button -> reset())
            .bounds(x + footerWidth + GAP, y, footerWidth, BUTTON_HEIGHT)
            .build());
    addRenderableWidget(
        Button.builder(CommonComponents.GUI_DONE, button -> save())
            .bounds(x + 2 * (footerWidth + GAP), y, footerWidth, BUTTON_HEIGHT)
            .build());
  }

  @Override
  protected void setInitialFocus() {
    if (focusCategory != null && client().getLastInputType().isKeyboard()) {
      for (CategoryRow row : categories.children()) {
        if (row.category == focusCategory) {
          ComponentPath.path(row.itemsButton, row, categories, this).applyFocus(true);
          break;
        }
      }
    } else {
      super.setInitialFocus();
    }
    focusCategory = null;
  }

  @Override
  public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
    super.render(graphics, mouseX, mouseY, delta);
    graphics.drawCenteredString(font, title, width / 2, 13, TEXT);
    boolean masterOff = !ItemModelResources.refinedToolsActive() || !masterEnabled.getAsBoolean();
    if (masterOff) {
      String message =
          ItemModelResources.refinedToolsActive() ? "master_off" : "refined_tools_required";
      graphics.drawCenteredString(font, text(message), width / 2, 27, SECONDARY);
    }

    if (saveError != null) {
      int y = height - 54;
      for (var line : font.split(saveError, contentWidth(width))) {
        graphics.drawCenteredString(font, line, width / 2, y, 0xffaaa0);
        y += 10;
      }
    } else if (undo != null && !masterOff) {
      graphics.drawCenteredString(
          font, text("category_updated", categoryName(undo.category())), width / 2, 27, SECONDARY);
    }
  }

  @Override
  public void onClose() {
    client().setScreen(parent);
  }

  private void setAll(Category category, boolean enabled) {
    Preferences next = draft.withAll(category, enabled);
    if (next.equals(draft)) return;
    undo = new Undo(category, draft);
    draft = next;
    clearSaveError();
    updateUndoButton();
  }

  private void setItem(ResourceLocation id, Category category, Choice choice) {
    if (choice == draft.choice(id)) return;
    draft = draft.withItem(id, category, choice);
    if (undo != null && undo.category() == category) undo = null;
    clearSaveError();
  }

  private void undoBulk() {
    Undo previous = undo;
    if (previous == null) return;
    draft = draft.restoreCategory(previous.category(), previous.preferences());
    undo = null;
    updateUndoButton();
  }

  private void reset() {
    draft = Preferences.defaults();
    undo = null;
    clearSaveError();
    updateUndoButton();
  }

  private void updateUndoButton() {
    undoButton.active = undo != null && saveError == null;
    undoButton.visible = undoButton.active;
  }

  private void clearSaveError() {
    if (saveError != null) {
      saveError = null;
      categories.setHeight(listBottom() - categories.getY());
    }
  }

  private int listBottom() {
    return height - (saveError == null ? 35 : 58);
  }

  private void showSaveError(Component message) {
    saveError = message;
    categories.setHeight(listBottom() - categories.getY());
    updateUndoButton();
  }

  private void save() {
    switch (HeldModelsConfig.save(original, draft)) {
      case CHANGED_MODELS -> {
        if (ItemModelResources.refinedToolsActive() && masterEnabled.getAsBoolean())
          client().reloadResourcePacks();
      }
      case CHANGED_ON_DISK -> {
        showSaveError(text("changed_on_disk"));
        return;
      }
      case WRITE_FAILED -> {
        showSaveError(text("write_failed"));
        return;
      }
      case UNCHANGED_MODELS -> {}
    }
    onClose();
  }

  private Minecraft client() {
    return Objects.requireNonNull(minecraft);
  }

  private static Component categoryName(Category category) {
    return text("category." + category.key());
  }

  private static Component state(boolean enabled) {
    return text(enabled ? "on" : "off");
  }

  private static MutableComponent text(String key, Object... args) {
    return Component.translatable("held_models.config." + key, args);
  }

  private static int contentWidth(int screenWidth) {
    return Math.min(460, screenWidth - 28);
  }

  private record Undo(Category category, Preferences preferences) {}

  private final class CategoryRow extends ContainerObjectSelectionList.Entry<CategoryRow> {
    private final Category category;
    private final Component name;
    private final Button itemsButton;
    private final List<Button> actions;
    private final boolean compact;

    CategoryRow(Category category, int buttonWidth, boolean compact) {
      this.category = category;
      name = categoryName(category);
      this.compact = compact;
      itemsButton =
          categoryButton(
              ITEMS, button -> client().setScreen(new ItemsScreen(category)), buttonWidth);
      actions =
          List.of(
              categoryButton(ENABLE_ALL, button -> setAll(category, true), buttonWidth),
              categoryButton(DISABLE_ALL, button -> setAll(category, false), buttonWidth),
              itemsButton);
    }

    private Button categoryButton(Component title, Button.OnPress press, int buttonWidth) {
      return Button.builder(title, press)
          .width(buttonWidth)
          .createNarration(message -> CommonComponents.joinForNarration(name, title, summary()))
          .build();
    }

    @Override
    public List<Button> children() {
      return actions;
    }

    @Override
    public List<Button> narratables() {
      return actions;
    }

    @Override
    public void render(
        GuiGraphics graphics,
        int index,
        int y,
        int x,
        int rowWidth,
        int rowHeight,
        int mouseX,
        int mouseY,
        boolean hovered,
        float delta) {
      graphics.drawString(font, name, x, compact ? y : y + 2, TEXT);
      graphics.drawString(font, summary(), x, compact ? y + 10 : y + 14, SECONDARY);
      int controlX = x + rowWidth + GAP;
      for (int actionIndex = actions.size() - 1; actionIndex >= 0; actionIndex--) {
        Button action = actions.get(actionIndex);
        controlX -= action.getWidth() + GAP;
        action.setPosition(controlX, y + (compact ? 20 : 3));
        action.render(graphics, mouseX, mouseY, delta);
      }
    }

    private Component summary() {
      return text(
          "summary", state(draft.categoryEnabled(category)), draft.exceptionCount(category));
    }
  }

  private final class ItemsScreen extends Screen {
    private final Category category;
    private final List<SupportedItem> items;
    private SettingsList<ItemRow> rows;
    private EditBox search;
    private String query = "";
    private @Nullable ResourceLocation focusItem;

    ItemsScreen(Category category) {
      super(categoryName(category));
      this.category = category;
      items =
          HeldModelsConfig.supportedItems().entrySet().stream()
              .filter(entry -> entry.getValue() == category)
              .flatMap(
                  entry ->
                      BuiltInRegistries.ITEM.getOptional(entry.getKey()).stream()
                          .map(
                              item ->
                                  SupportedItem.create(entry.getKey(), item.getDefaultInstance())))
              .sorted(
                  Comparator.comparing(SupportedItem::searchName).thenComparing(SupportedItem::id))
              .toList();
    }

    @Override
    protected void init() {
      double scroll = rows == null ? 0 : rows.getScrollAmount();
      int rowWidth = contentWidth(width);
      Component hint = text("search");
      search =
          addRenderableWidget(
              new EditBox(font, (width - rowWidth) / 2, 43, rowWidth, BUTTON_HEIGHT, hint));
      search.setHint(hint);
      search.setMaxLength(256);
      search.setValue(query);
      rows =
          addRenderableWidget(new SettingsList<>(client(), width, rowWidth, 70, height - 34, 26));
      filter(query);
      rows.setScrollAmount(scroll);
      search.setResponder(
          value -> {
            focusItem = null;
            filter(value);
          });

      int backWidth = Math.min(150, rowWidth);
      addRenderableWidget(
          Button.builder(CommonComponents.GUI_BACK, button -> onClose())
              .bounds((width - backWidth) / 2, height - FOOTER_BUTTON_Y, backWidth, BUTTON_HEIGHT)
              .build());
    }

    @Override
    protected void setInitialFocus() {
      if (!client().getLastInputType().isKeyboard()) return;
      for (ItemRow row : rows.children()) {
        if (row.item.id().equals(focusItem)) {
          ComponentPath.path(row.choiceButton, row, rows, this).applyFocus(true);
          return;
        }
      }
      setInitialFocus(search);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
      super.render(graphics, mouseX, mouseY, delta);
      graphics.drawCenteredString(font, title, width / 2, 13, TEXT);
      int x = (width - contentWidth(width)) / 2;
      graphics.drawString(
          font, text("category_default", state(draft.categoryEnabled(category))), x, 29, SECONDARY);
      if (rows.children().isEmpty()) {
        graphics.drawCenteredString(
            font, text(items.isEmpty() ? "no_items" : "no_matches"), width / 2, 81, SECONDARY);
      }
    }

    @Override
    public void onClose() {
      focusCategory = category;
      client().setScreen(HeldModelsConfigScreen.this);
    }

    private void filter(String value) {
      query = value;
      String term = query.strip().toLowerCase(Locale.ROOT);
      rows.clearFocusAndEntries();
      for (SupportedItem item : items) {
        if (item.searchName().contains(term) || item.id().toString().contains(term))
          rows.append(new ItemRow(item));
      }
      rows.setScrollAmount(0);
    }

    private void selectChoice(SupportedItem item) {
      focusItem = item.id();
      var popup =
          new PopupScreen.Builder(this, item.name())
              .setWidth(Math.min(width - 20, 380))
              .setMessage(label(item, draft.choice(item.id())));
      for (Choice choice : Choice.values()) {
        Component buttonLabel =
            switch (choice) {
              case USE_CATEGORY -> text("use_category");
              case ON -> state(true);
              case OFF -> state(false);
            };
        popup.addButton(
            buttonLabel,
            screen -> {
              setItem(item.id(), category, choice);
              screen.onClose();
            });
      }
      client().setScreen(popup.build());
    }

    private Component label(SupportedItem item, Choice choice) {
      return choice == Choice.USE_CATEGORY
          ? text("inherited", state(draft.enabled(item.id(), category)))
          : state(choice == Choice.ON);
    }

    private final class ItemRow extends ContainerObjectSelectionList.Entry<ItemRow> {
      private final SupportedItem item;
      private final Button choiceButton;
      private final List<Button> actions;

      ItemRow(SupportedItem item) {
        this.item = item;
        Component selection = label(item, draft.choice(item.id()));
        int choiceWidth =
            Math.max(
                116,
                20
                    + Math.max(
                        font.width(text("inherited", state(true))),
                        font.width(text("inherited", state(false)))));
        choiceButton =
            Button.builder(selection.copy().append(" ▾"), button -> selectChoice(item))
                .width(choiceWidth)
                .tooltip(
                    Tooltip.create(
                        CommonComponents.joinLines(
                            item.name(), Component.literal(item.id().toString()))))
                .createNarration(
                    message -> CommonComponents.joinForNarration(item.name(), selection))
                .build();
        actions = List.of(choiceButton);
      }

      @Override
      public List<Button> children() {
        return actions;
      }

      @Override
      public List<Button> narratables() {
        return actions;
      }

      @Override
      public void render(
          GuiGraphics graphics,
          int index,
          int y,
          int x,
          int rowWidth,
          int rowHeight,
          int mouseX,
          int mouseY,
          boolean hovered,
          float delta) {
        renderCatalogueIcon(graphics, item.stack(), x, y + 2);
        int controlX = x + rowWidth - choiceButton.getWidth();
        int labelX = x + 23;
        var label =
            Language.getInstance()
                .getVisualOrder(font.substrByWidth(item.name(), controlX - labelX - GAP));
        graphics.drawString(font, label, labelX, y + 6, TEXT);
        choiceButton.setPosition(controlX, y);
        choiceButton.render(graphics, mouseX, mouseY, delta);
      }
    }
  }

  private static void renderCatalogueIcon(GuiGraphics graphics, ItemStack stack, int x, int y) {
    var client = Minecraft.getInstance();
    if (client.level != null) {
      graphics.renderItem(stack, x, y);
      return;
    }

    // Item model overrides can consult a server configuration before a world is loaded.
    var renderer = client.getItemRenderer();
    var model = renderer.getItemModelShaper().getItemModel(stack);
    if (model.isCustomRenderer()) return;
    var pose = graphics.pose();
    boolean flat = !model.usesBlockLight();
    pose.pushPose();
    try {
      pose.translate(x + 8, y + 8, 150);
      pose.scale(16.0f, -16.0f, 16.0f);
      if (flat) Lighting.setupForFlatItems();
      renderer.render(
          stack,
          ItemDisplayContext.GUI,
          false,
          pose,
          graphics.bufferSource(),
          LightTexture.FULL_BRIGHT,
          OverlayTexture.NO_OVERLAY,
          model);
      graphics.flush();
    } finally {
      if (flat) Lighting.setupFor3DItems();
      pose.popPose();
    }
  }

  private record SupportedItem(
      ResourceLocation id, ItemStack stack, Component name, String searchName) {
    static SupportedItem create(ResourceLocation id, ItemStack stack) {
      // Providers can need server config to name a specific stack.
      Component name =
          Minecraft.getInstance().level == null
              ? Component.translatableWithFallback(
                  stack.getItem().getDescriptionId(), id.toString())
              : stack.getHoverName();
      return new SupportedItem(id, stack, name, name.getString().toLowerCase(Locale.ROOT));
    }
  }

  private static final class SettingsList<E extends ContainerObjectSelectionList.Entry<E>>
      extends ContainerObjectSelectionList<E> {
    private final int rowWidth;

    SettingsList(Minecraft client, int width, int rowWidth, int top, int bottom, int rowHeight) {
      super(client, width, Math.max(1, bottom - top), top, rowHeight);
      this.rowWidth = rowWidth;
    }

    @Override
    public int getRowWidth() {
      return rowWidth;
    }

    @Override
    protected int getScrollbarPosition() {
      return getRowRight() + 4;
    }

    void append(E row) {
      addEntry(row);
    }

    void clearFocusAndEntries() {
      setFocused(null);
      clearEntries();
    }
  }
}
