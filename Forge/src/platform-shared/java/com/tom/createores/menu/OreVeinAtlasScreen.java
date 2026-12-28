package com.tom.createores.menu;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Widget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.gui.element.GuiGameElement;

import com.tom.createores.CreateOreExcavation;
import com.tom.createores.item.OreVeinAtlasItem;
import com.tom.createores.network.NetworkHandler;
import com.tom.createores.network.OreVeinAtlasClickPacket;
import com.tom.createores.network.OreVeinAtlasClickPacket.Option;
import com.tom.createores.network.OreVeinAtlasClickPacket2;
import com.tom.createores.recipe.VeinRecipe;
import com.tom.createores.util.DimChunkPos;
import com.tom.createores.util.NumberFormatter;
import com.tom.createores.util.ThreeState;

public class OreVeinAtlasScreen extends AbstractContainerScreen<OreVeinAtlasMenu> {
	private static final ResourceLocation GUI_TEXTURES = ResourceLocation.tryBuild(CreateOreExcavation.MODID, "textures/gui/atlas.png");
	private static final ResourceLocation EXCLUDE = ResourceLocation.tryBuild(CreateOreExcavation.MODID, "textures/gui/atlas_exclude.png");
	private static final ResourceLocation TARGET = ResourceLocation.tryBuild(CreateOreExcavation.MODID, "textures/gui/atlas_target.png");
	private static final ResourceLocation BUTTON_LOCATION = ResourceLocation.tryBuild(CreateOreExcavation.MODID, "textures/gui/atlas_buttons.png");
	private static final ResourceLocation SHOW = ResourceLocation.tryBuild(CreateOreExcavation.MODID, "textures/gui/atlas_show.png");
	private static final ResourceLocation HIDE = ResourceLocation.tryBuild(CreateOreExcavation.MODID, "textures/gui/atlas_hidden.png");

	private static final Button.OnPress NULL_PRESS = b -> {};

	private List<Vein> veinsList = new ArrayList<>();
	private List<VeinRecipe> veinTypesList = new ArrayList<>();
	private List<Vein> veinsListSorted = new ArrayList<>();
	private List<VeinRecipe> veinTypesListSorted = new ArrayList<>();
	private Set<ResourceLocation> excluded = new HashSet<>();
	private String target;
	private VeinsListWidget discovered;
	private VeinTypesListWidget veinTypes;
	private Component veinTypesTitle = Component.translatable("info.coe.atlas.vein_types");
	private PageButton backButton;
	private Vein selected;
	private boolean showHidden;
	private ToggleHideButton toggleHideButton;

	public OreVeinAtlasScreen(OreVeinAtlasMenu p_97741_, Inventory p_97742_, Component p_97743_) {
		super(p_97741_, p_97742_, p_97743_);
	}

	@Override
	protected void renderBg(PoseStack gr, float partial, int mx, int my) {
		drawTexture(gr, GUI_TEXTURES, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, 512, 256);
	}

	@Override
	protected void init() {
		imageWidth = 282;
		imageHeight = 182;
		super.init();
		int i = this.leftPos;
		int j = this.topPos;
		discovered = addRenderableWidget(new VeinsListWidget(i + 20, j + 24, 110, 140));
		veinTypes = addRenderableWidget(new VeinTypesListWidget(i + 150, j + 24, 110, 140));
		backButton = addRenderableWidget(new PageButton(i + 20 + 4, j + 24 + 140 - 12, false, p_98287_ -> this.pageBack(), true));
		toggleHideButton = addRenderableWidget(new ToggleHideButton(i + 118, j + 9, b -> toggleHide()));
		toggleHideButton.setTooltip(Component.translatable("tooltip.coe.atlas.show_hide"));
		backButton.active = false;
		discovered.list = () -> veinsListSorted;
		veinTypes.list = () -> veinTypesListSorted;
		fillLists();
		updateVeinsList();
		updateVeinTypesList();
		discovered.updateContent();
		veinTypes.updateContent();
	}

	private void toggleHide() {
		if (selected != null) {
			toggleHideButton.hideMode = selected.hidden = !selected.hidden;
			send2(OreVeinAtlasClickPacket2.Option.TOGGLE_HIDE, veinsList.indexOf(selected));
			updateVeinsList();
		} else {
			toggleHideButton.hideMode = showHidden = !showHidden;
			updateVeinsList();
		}
	}

	private void pageBack() {
		backButton.active = false;
		discovered.setVisible(true);
		selected = null;
		toggleHideButton.hideMode = showHidden;
		toggleHideButton.setTooltip(Component.translatable("tooltip.coe.atlas.show_hide"));
		toggleHideButton.x = leftPos + 118;
		toggleHideButton.y = topPos + 9;
	}

	public void setSelected(Vein selected) {
		this.selected = selected;
		toggleHideButton.hideMode = selected.hidden;
		toggleHideButton.setTooltip(Component.translatable("tooltip.coe.atlas.hide_vein"));
		toggleHideButton.x = leftPos + 18;
		toggleHideButton.y = topPos + 24;
	}

	private void updateVeinTypesList() {
		veinTypesListSorted.clear();
		veinTypesListSorted.addAll(veinTypesList);
		veinTypes.updateContent();
	}

	private void updateVeinsList() {
		veinsListSorted.clear();
		veinsList.stream().filter(e -> e.hidden == showHidden).forEach(veinsListSorted::add);
		discovered.updateContent();
	}

	private void fillLists() {
		veinsList.clear();
		veinTypesList.clear();
		excluded.clear();
		ItemStack is = menu.getHeldItem();
		CompoundTag tag = is.getTag();
		if (tag == null)return;
		target = tag.getString(OreVeinAtlasItem.TARGET);
		ListTag disc = tag.getList(OreVeinAtlasItem.DISCOVERED, Tag.TAG_STRING);
		ListTag veins = tag.getList(OreVeinAtlasItem.VEINS, Tag.TAG_COMPOUND);
		ListTag exc = tag.getList(OreVeinAtlasItem.EXCLUDE, Tag.TAG_STRING);

		for (int i = 0;i < disc.size(); i++) {
			ResourceLocation v = ResourceLocation.tryParse(disc.getString(i));
			if (Minecraft.getInstance().level.getRecipeManager().byKey(v).orElse(null) instanceof VeinRecipe vr) {
				veinTypesList.add(vr);
			}
		}

		for (int i = 0;i < veins.size(); i++) {
			var v = veins.getCompound(i);
			int x = v.getInt(OreVeinAtlasItem.POS_X);
			int z = v.getInt(OreVeinAtlasItem.POS_Z);
			var vid = ResourceLocation.tryParse(v.getString(OreVeinAtlasItem.VEIN_ID));
			var dim = ResourceLocation.tryParse(v.getString(OreVeinAtlasItem.DIMENSION));
			var pos = new DimChunkPos(ResourceKey.create(Registry.DIMENSION_REGISTRY, dim), x, z);
			float size = v.getFloat(OreVeinAtlasItem.SIZE);
			boolean hide = v.getBoolean(OreVeinAtlasItem.HIDE);
			if (Minecraft.getInstance().level.getRecipeManager().byKey(vid).orElse(null) instanceof VeinRecipe vr) {
				veinsList.add(new Vein(pos, vr, size, hide));
			}
		}

		for (int i = 0;i < exc.size(); i++) {
			ResourceLocation v = ResourceLocation.tryParse(exc.getString(i));
			if (v != null)excluded.add(v);
		}
	}

	@Override
	public void render(PoseStack st, int mouseX, int mouseY, float partialTicks) {
		this.renderBackground(st);
		super.render(st, mouseX, mouseY, partialTicks);

		if (selected != null) {
			st.pushPose();
			st.translate(this.leftPos + 60, this.topPos + 40, 0);
			float f = 2f;
			st.scale(f, f, f);
			GuiGameElement.of(selected.recipe.icon).render(st);
			st.popPose();

			var t = selected.recipe.veinName;
			font.draw(st, t, this.leftPos + 75 - font.width(t) / 2, this.topPos + 80, 4210752);

			long size = getVeinSize();
			if (size == 0)
				t = Component.translatable("info.coe.atlas.vein_size.infinite");
			else
				t = Component.literal("~" + NumberFormatter.formatNumber(size));
			t = Component.translatable("info.coe.atlas.vein_size", t);
			font.draw(st, t, this.leftPos + 15, this.topPos + 100, 4210752);

			t = Component.translatable("info.coe.atlas.location");
			font.draw(st, t, this.leftPos + 15, this.topPos + 110, 4210752);
			t = Component.translatable("info.coe.atlas.location2", Math.round((selected.pos.x * 16 + 8) / 10f) * 10, Math.round((selected.pos.z * 16 + 8) / 10f) * 10);
			font.draw(st, t, this.leftPos + 25, this.topPos + 120, 4210752);
			t = Component.translatable("info.coe.atlas.dimension", selected.pos.dimension.location().toString());
			font.draw(st, t, this.leftPos + 15, this.topPos + 130, 4210752);
		}

		for (Widget w : renderables) {
			if (w instanceof TooltipButton b && b.visible && b.isMouseOver(mouseX, mouseY) && b.tooltip != null) {
				renderTooltip(st, b.tooltip, mouseX, mouseY);
				break;
			}
		}
	}

	private static void drawTexture(PoseStack st, ResourceLocation texture, int x, int y, int u, int v, int w, int h, int texW, int texH) {
		drawTexture(st, texture, x, y, w, h, u, v, w, h, texW, texH);
	}

	private static void drawTexture(PoseStack st, ResourceLocation texture, int x, int y, int w, int h, int u, int v, int uw, int vh, int texW, int texH) {
		RenderSystem.setShader(GameRenderer::getPositionTexShader);
		RenderSystem.setShaderTexture(0, texture);
		GuiComponent.blit(st, x, y, w, h, u, v, uw, vh, texW, texH);
	}

	/** Buttons are smaller than the 200x20 texture, so they are put together from its 4 corners */
	private static void renderButtonBackground(PoseStack st, AbstractWidget btn, float alpha, int v) {
		RenderSystem.setShader(GameRenderer::getPositionTexShader);
		RenderSystem.setShaderTexture(0, BUTTON_LOCATION);
		RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.enableDepthTest();
		int left = btn.getWidth() / 2, right = btn.getWidth() - left;
		int top = btn.getHeight() / 2, bottom = btn.getHeight() - top;
		GuiComponent.blit(st, btn.x, btn.y, 0, v, left, top, 256, 256);
		GuiComponent.blit(st, btn.x + left, btn.y, 200 - right, v, right, top, 256, 256);
		GuiComponent.blit(st, btn.x, btn.y + top, 0, v + 20 - bottom, left, bottom, 256, 256);
		GuiComponent.blit(st, btn.x + left, btn.y + top, 200 - right, v + 20 - bottom, right, bottom, 256, 256);
		RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/** Centers the text, or scrolls it back and forth if it doesn't fit */
	private static void renderScrollingString(PoseStack st, Font font, Component text, int minX, int minY, int maxX, int maxY, int color) {
		int textWidth = font.width(text);
		int y = (minY + maxY - 9) / 2 + 1;
		int width = maxX - minX;
		if (textWidth > width) {
			int overflow = textWidth - width;
			double time = Util.getMillis() / 1000.0D;
			double period = Math.max(overflow * 0.5D, 3.0D);
			double pos = Math.sin((Math.PI / 2D) * Math.cos((Math.PI * 2D) * time / period)) / 2.0D + 0.5D;
			GuiComponent.enableScissor(minX, minY, maxX, maxY);
			GuiComponent.drawString(st, font, text, minX - (int) Mth.lerp(pos, 0.0D, overflow), y, color);
			GuiComponent.disableScissor();
		} else {
			GuiComponent.drawCenteredString(st, font, text, (minX + maxX) / 2, y, color);
		}
	}

	private long getVeinSize() {
		if (selected.recipe.isFinite() != ThreeState.NEVER) {
			if (selected.recipe.isFinite() == ThreeState.DEFAULT && menu.isDefaultInfinite())return 0L;
			// Recipes synced from the server are already multiplied by the finite vein base amount
			long min = selected.recipe.getMinAmountClient();
			long max = selected.recipe.getMaxAmountClient();
			return Math.round((max - min) * (double) selected.size + min);
		}
		return 0L;
	}

	@Override
	protected void renderLabels(PoseStack gr, int pMouseX, int pMouseY) {
		font.draw(gr, title, 75 - font.width(title) / 2, 16, 4210752);
		font.draw(gr, veinTypesTitle, 205 - font.width(veinTypesTitle) / 2, 16, 4210752);
	}

	private static class Vein {
		private final DimChunkPos pos;
		private final VeinRecipe recipe;
		private final float size;
		private boolean hidden;

		public Vein(DimChunkPos pos, VeinRecipe recipe, float size, boolean hidden) {
			this.pos = pos;
			this.recipe = recipe;
			this.size = size;
			this.hidden = hidden;
		}

		@Override
		public int hashCode() {
			final int prime = 31;
			int result = 1;
			result = prime * result + ((pos == null) ? 0 : pos.hashCode());
			result = prime * result + ((recipe == null) ? 0 : recipe.id.hashCode());
			result = prime * result + Float.floatToIntBits(size);
			return result;
		}

		@Override
		public boolean equals(Object obj) {
			if (this == obj) return true;
			if (obj == null) return false;
			if (getClass() != obj.getClass()) return false;
			Vein other = (Vein) obj;
			if (pos == null) {
				if (other.pos != null) return false;
			} else if (!pos.equals(other.pos)) return false;
			if (recipe == null) {
				if (other.recipe != null) return false;
			} else if (!recipe.id.equals(other.recipe.id)) return false;
			if (Float.floatToIntBits(size) != Float.floatToIntBits(other.size)) return false;
			return true;
		}
	}

	private static record VeinWidgetHolder(VeinInfoButton btn) {}

	private class VeinsListWidget extends PagedListWidget<VeinWidgetHolder, Vein> {

		public VeinsListWidget(int x, int y, int w, int h) {
			super(x, y, w, h, 20);
		}

		@Override
		protected <W extends AbstractWidget> W addWidgetToGUI(W w) {
			return addRenderableWidget(w);
		}

		@Override
		protected VeinWidgetHolder makeElement(int x, int y) {
			return new VeinWidgetHolder(addRenderableWidget(new VeinInfoButton(x, y, 110)));
		}

		@Override
		protected void updateElement(VeinWidgetHolder element, Vein data) {
			element.btn.visible = data != null;
			if (data != null) {
				element.btn.setVein(data);
			}
		}
	}

	private static abstract class TooltipButton extends Button {
		private Component tooltip;

		private TooltipButton(int pX, int pY, int pWidth, int pHeight, Button.OnPress pOnPress) {
			super(pX, pY, pWidth, pHeight, Component.empty(), pOnPress);
		}

		public void setTooltip(Component tooltip) {
			this.tooltip = tooltip;
		}
	}

	private class VeinTypeButton extends TooltipButton {
		protected VeinRecipe recipe;

		private VeinTypeButton(int pX, int pY, int pWidth, int pHeight) {
			super(pX, pY, pWidth, pHeight, NULL_PRESS);
		}

		@Override
		public void renderButton(PoseStack pPoseStack, int pMouseX, int pMouseY, float pPartialTick) {
			Minecraft minecraft = Minecraft.getInstance();
			renderButtonBackground(pPoseStack, this, this.alpha, this.getBtnTextureY());
			int i = isHovered ? 0xFCFCA0 : 0xC0C0C0;
			this.renderScrollingText(pPoseStack, minecraft.font, 20, i | Mth.ceil(this.alpha * 255.0F) << 24);
			renderItem(pPoseStack);
		}

		protected void renderItem(PoseStack pPoseStack) {
			GuiGameElement.of(recipe.icon).at(x + 1, y + 1).render(pPoseStack);
		}

		protected void renderScrollingText(PoseStack pPoseStack, Font pFont, int pWidth, int pColor) {
			int i = this.x + pWidth;
			int j = this.x + this.getWidth();
			OreVeinAtlasScreen.renderScrollingString(pPoseStack, pFont, this.getMessage(), i, this.y, j, this.y + this.getHeight(), pColor);
		}

		private int getBtnTextureY() {
			int i = 1;
			if (!this.active) {
				i = 0;
			} else if (this.isHoveredOrFocused()) {
				i = 2;
			}

			return 46 + i * 20;
		}

		public Component createTooltip() {
			return null;
		}

		public void updateTooltip() {
			setTooltip(createTooltip());
		}

		@Override
		public void onPress() {
		}
	}

	private class ToggleHideButton extends TooltipButton {
		private boolean hideMode;

		private ToggleHideButton(int pX, int pY, Button.OnPress pOnPress) {
			super(pX, pY, 16, 16, pOnPress);
		}

		@Override
		public void renderButton(PoseStack pPoseStack, int pMouseX, int pMouseY, float pPartialTick) {
			renderButtonBackground(pPoseStack, this, this.alpha, this.getBtnTextureY());
			drawTexture(pPoseStack, hideMode ? HIDE : SHOW, this.x, this.y, 16, 16, 0, 0, 16, 16, 16, 16);
		}

		private int getBtnTextureY() {
			int i = 1;
			if (!this.active) {
				i = 0;
			} else if (this.isHoveredOrFocused()) {
				i = 2;
			}

			return 46 + i * 20;
		}
	}

	private class VeinInfoButton extends VeinTypeButton {
		private Vein vein;

		private VeinInfoButton(int pX, int pY, int pWidth) {
			super(pX, pY, pWidth, 20);
		}

		@Override
		public void onPress() {
			discovered.setVisible(false);
			backButton.active = true;
			setSelected(vein);
		}

		public void setVein(Vein vein) {
			this.vein = vein;
			recipe = vein.recipe;
			setMessage(vein.recipe.getName());
		}
	}

	private class VeinTargetButton extends VeinTypeButton {
		private Component TT_TARGET;
		private Component TT_SWITCH_TARGET;
		private Component TT_SET_TARGET;

		private VeinTargetButton(int pX, int pY, int pWidth) {
			super(pX, pY, pWidth, 10);
			TT_TARGET = Component.translatable("tooltip.coe.atlas.target");
			TT_SWITCH_TARGET = Component.translatable("tooltip.coe.atlas.switch_target");
			TT_SET_TARGET = Component.translatable("tooltip.coe.atlas.set_target");
		}

		@Override
		protected void renderItem(PoseStack pPoseStack) {
			pPoseStack.pushPose();
			pPoseStack.translate(x + 1, y + 1, 0);
			float f = 0.5f;
			pPoseStack.scale(f, f, f);
			GuiGameElement.of(recipe.icon).render(pPoseStack);
			pPoseStack.popPose();

			if (target != null && !target.isEmpty() && target.equals(recipe.id.toString())) {
				drawTexture(pPoseStack, TARGET, this.x + 10, this.y + 1, 8, 8, 0, 0, 16, 16, 16, 16);
			}
		}

		@Override
		public Component createTooltip() {
			if(target != null && !target.isEmpty()) {
				if (target.equals(recipe.id.toString()))
					return TT_TARGET;
				else
					return TT_SWITCH_TARGET;
			} else {
				return TT_SET_TARGET;
			}
		}

		@Override
		public void onPress() {
			if(target != null && !target.isEmpty()) {
				if (target.equals(recipe.id.toString()))target(null);
				else target(recipe);
			} else {
				target(recipe);
			}
		}
	}

	private class VeinExcludeButton extends TooltipButton {
		private VeinRecipe data;
		private Component TT_EXCLUDE;
		private Component TT_INCLUDE;

		protected VeinExcludeButton(int pX, int pY) {
			super(pX, pY, 10, 10, NULL_PRESS);
			TT_EXCLUDE = Component.translatable("tooltip.coe.atlas.exclude");
			TT_INCLUDE = Component.translatable("tooltip.coe.atlas.include");
		}

		@Override
		public void renderButton(PoseStack pPoseStack, int pMouseX, int pMouseY, float pPartialTick) {
			renderButtonBackground(pPoseStack, this, this.alpha, this.getBtnTextureY());

			if (excluded.contains(data.id)) {
				drawTexture(pPoseStack, EXCLUDE, this.x + 1, this.y + 1, 8, 8, 0, 0, 16, 16, 16, 16);
			}
		}

		private int getBtnTextureY() {
			int i = 1;
			if (!this.active) {
				i = 0;
			} else if (this.isHoveredOrFocused()) {
				i = 2;
			}

			return 106 + i * 20;
		}

		@Override
		public void onPress() {
			if(excluded.contains(data.id)) {
				exclude(data, false);
			} else {
				exclude(data, true);
			}
		}

		public Component createTooltip() {
			if(excluded.contains(data.id)) {
				return TT_EXCLUDE;
			} else {
				return TT_INCLUDE;
			}
		}

		public void updateTooltip() {
			setTooltip(createTooltip());
		}
	}

	private static record VeinTypeWidgetHolder(VeinTargetButton btn, VeinExcludeButton trg) {}

	private class VeinTypesListWidget extends PagedListWidget<VeinTypeWidgetHolder, VeinRecipe> {

		public VeinTypesListWidget(int x, int y, int w, int h) {
			super(x, y, w, h, 10);
		}

		@Override
		protected <W extends AbstractWidget> W addWidgetToGUI(W w) {
			return addRenderableWidget(w);
		}

		@Override
		protected VeinTypeWidgetHolder makeElement(int x, int y) {
			return new VeinTypeWidgetHolder(
					addRenderableWidget(new VeinTargetButton(x, y, 100)),
					addRenderableWidget(new VeinExcludeButton(x + 100, y))
					);
		}

		@Override
		protected void updateElement(VeinTypeWidgetHolder element, VeinRecipe data) {
			element.btn.visible = data != null;
			element.trg.visible = data != null;
			if (data != null) {
				element.btn.recipe = data;
				element.btn.setMessage(data.getName());
				element.btn.updateTooltip();
				element.trg.data = data;
				element.trg.updateTooltip();
			}
		}
	}

	public void exclude(VeinRecipe data, boolean ex) {
		if (ex) {
			excluded.add(data.id);
			target = null;
			send(Option.ADD_EXCLUDE, data.id);
		} else {
			excluded.remove(data.id);
			send(Option.REMOVE_EXCLUDE, data.id);
		}
		veinTypes.updateContent();
	}

	private void send(Option opt, ResourceLocation id) {
		NetworkHandler.sendDataToServer(new OreVeinAtlasClickPacket(opt, id));
	}

	private void send2(OreVeinAtlasClickPacket2.Option opt, int id) {
		NetworkHandler.sendDataToServer(new OreVeinAtlasClickPacket2(opt, id));
	}

	public void target(VeinRecipe data) {
		if (data != null) {
			target = data.id.toString();
			send(Option.SET_TARGET, data.id);
		} else {
			target = null;
			send(Option.REMOVE_TARGET, null);
		}
		veinTypes.updateContent();
	}
}
