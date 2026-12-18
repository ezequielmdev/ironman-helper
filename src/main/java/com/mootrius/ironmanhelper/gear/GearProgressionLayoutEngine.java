package com.mootrius.ironmanhelper.gear;

import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.inject.Singleton;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

/**
 * Computes a deterministic, overlap-free, single-composition serpentine roadmap layout
 * inspired by classic OSRS Gear Progression charts:
 *  - Main-path inventory panels flow left-to-right, curve smoothly down, then right-to-left (S-curve)
 *  - Optional and Alternative groups branch cleanly above/below their anchor panels with connectors
 *  - Explicit stage bands (Early / Mid / Late / End Game) and clickable per-item hitboxes
 */
@Singleton
public class GearProgressionLayoutEngine
{
	private static final int MAIN_GROUPS_PER_ROW = 4;
	private static final double OUTER_MARGIN_X = 110.0;
	private static final double HEADER_HEIGHT = 112.0;
	private static final double FOOTER_LEGEND_HEIGHT = 76.0;
	private static final double GROUP_GAP_X = 48.0;
	private static final double ROW_GAP_Y = 54.0;
	private static final double BRANCH_GAP_Y = 30.0;
	private static final double GROUP_PAD_X = 12.0;
	private static final double GROUP_PAD_BOTTOM = 10.0;
	private static final double SLOT_GAP = 8.0;

	@Data
	@Builder
	public static class LayoutOptions
	{
		@Builder.Default
		private int spriteSize = 36;
		@Builder.Default
		private boolean showItemNames = false;
		@Builder.Default
		private boolean showChapters = true;
	}

	@Data
	@AllArgsConstructor
	public static class PlacedNode
	{
		private final GearProgressionNode node;
		private final String groupId;
		private final Rectangle2D.Double slotBounds;
		private final Rectangle2D.Double spriteBounds;
	}

	@Data
	@AllArgsConstructor
	public static class PlacedGroup
	{
		private final GearGroup group;
		private final Rectangle2D.Double bounds;
		private final int rowIndex;
		private final boolean rowLeftToRight;
		private final List<PlacedNode> placedNodes;
	}

	@Data
	@AllArgsConstructor
	public static class BranchConnector
	{
		private final GearGroup.BranchType type;
		private final Point2D.Double from;
		private final Point2D.Double to;
		private final String label;
	}

	@Data
	@AllArgsConstructor
	public static class StageZone
	{
		private final GearStage stage;
		private final double yTop;
		private final double yBottom;
	}

	@Data
	public static class LayoutResult
	{
		private final double width;
		private final double height;
		private final List<PlacedGroup> groups;
		private final Map<String, PlacedNode> nodesById;
		private final Map<Integer, Rectangle2D.Double> chapterBounds;
		private final List<StageZone> stageZones;
		private final Path2D.Double mainSerpentinePath;
		private final Point2D.Double pathStartPoint;
		private final Point2D.Double pathEndPoint;
		private final List<BranchConnector> branchConnectors;
		private final Rectangle2D.Double legendBounds;
	}

	public LayoutResult computeLayout(
		List<GearGroup> allGroups,
		GearProgressionFilter filter,
		GearProgressionState state,
		LayoutOptions options)
	{
		LayoutOptions opts = options != null ? options : LayoutOptions.builder().build();
		int spriteSize = Math.max(24, Math.min(56, opts.getSpriteSize()));
		double slotW = opts.isShowItemNames() ? Math.max(spriteSize + 36, 76) : (spriteSize + 14);
		double slotH = opts.isShowItemNames() ? (spriteSize + 28) : (spriteSize + 14);
		double groupHeaderH = opts.isShowChapters() ? 22.0 : 10.0;

		// Filter nodes within each group while preserving main/branch structure
		List<GearGroup> visibleMain = new ArrayList<>();
		Map<String, List<GearGroup>> branchesByAnchor = new LinkedHashMap<>();
		List<GearGroup> orphanBranches = new ArrayList<>();

		for (GearGroup grp : allGroups)
		{
			List<GearProgressionNode> matching = new ArrayList<>();
			for (GearProgressionNode node : grp.getNodes())
			{
				GearProgressionState.NodeEvaluation eval = state != null ? state.getEvaluation(node.getId()) : null;
				if (filter == null || filter.matches(node, eval))
				{
					matching.add(node);
				}
			}
			if (matching.isEmpty())
			{
				continue;
			}
			GearGroup filtered = GearGroup.builder()
				.id(grp.getId())
				.title(grp.getTitle())
				.stage(grp.getStage())
				.chapterId(grp.getChapterId())
				.chapterNumber(grp.getChapterNumber())
				.orderIndex(grp.getOrderIndex())
				.branchType(grp.getBranchType())
				.badgeLabel(grp.getBadgeLabel())
				.anchorMainGroupId(grp.getAnchorMainGroupId())
				.nodes(matching)
				.build();

			if (filtered.isBranch())
			{
				if (filtered.getAnchorMainGroupId() != null)
				{
					branchesByAnchor.computeIfAbsent(filtered.getAnchorMainGroupId(), k -> new ArrayList<>()).add(filtered);
				}
				else
				{
					orphanBranches.add(filtered);
				}
			}
			else
			{
				visibleMain.add(filtered);
			}
		}

		// If filters hid anchor main groups, promote their branches so filtered items stay visible!
		SetOfIds mainIds = new SetOfIds(visibleMain);
		for (Map.Entry<String, List<GearGroup>> entry : new ArrayList<>(branchesByAnchor.entrySet()))
		{
			if (!mainIds.contains(entry.getKey()))
			{
				orphanBranches.addAll(entry.getValue());
				branchesByAnchor.remove(entry.getKey());
			}
		}
		if (!orphanBranches.isEmpty())
		{
			visibleMain.addAll(orphanBranches);
		}

		if (visibleMain.isEmpty())
		{
			return emptyLayout();
		}

		// Split main groups into serpentine rows (max MAIN_GROUPS_PER_ROW per row, breaking cleanly on stage change)
		List<List<GearGroup>> rows = new ArrayList<>();
		List<GearGroup> currentRow = new ArrayList<>();
		for (GearGroup mg : visibleMain)
		{
			boolean stageChanged = !currentRow.isEmpty() && currentRow.get(0).getStage() != mg.getStage();
			if (currentRow.size() >= MAIN_GROUPS_PER_ROW || stageChanged)
			{
				rows.add(currentRow);
				currentRow = new ArrayList<>();
			}
			currentRow.add(mg);
		}
		if (!currentRow.isEmpty())
		{
			rows.add(currentRow);
		}

		// Precompute dimensions of every group box
		Map<String, double[]> boxSizes = new HashMap<>();
		for (List<GearGroup> row : rows)
		{
			for (GearGroup g : row)
			{
				boxSizes.put(g.getId(), measureGroup(g.getNodes().size(), slotW, slotH, groupHeaderH));
				for (GearGroup br : branchesByAnchor.getOrDefault(g.getId(), Collections.emptyList()))
				{
					boxSizes.put(br.getId(), measureGroup(br.getNodes().size(), slotW, slotH, groupHeaderH));
				}
			}
		}

		// Compute row widths to find total logical canvas width
		double maxRowWidth = 760.0;
		for (List<GearGroup> row : rows)
		{
			double w = 0;
			for (int i = 0; i < row.size(); i++)
			{
				GearGroup g = row.get(i);
				double gw = boxSizes.get(g.getId())[0];
				List<GearGroup> brs = branchesByAnchor.getOrDefault(g.getId(), Collections.emptyList());
				if (!brs.isEmpty())
				{
					double brTotalW = 0;
					for (int b = 0; b < brs.size(); b++)
					{
						brTotalW += boxSizes.get(brs.get(b).getId())[0];
						if (b > 0)
						{
							brTotalW += 16.0;
						}
					}
					gw = Math.max(gw, brTotalW);
				}
				w += gw;
				if (i > 0)
				{
					w += GROUP_GAP_X;
				}
			}
			maxRowWidth = Math.max(maxRowWidth, w);
		}

		double totalWidth = maxRowWidth + OUTER_MARGIN_X * 2.0;

		// Position rows top-to-bottom in S-curve order
		List<PlacedGroup> placedGroups = new ArrayList<>();
		Map<String, PlacedNode> placedNodesById = new LinkedHashMap<>();
		Map<Integer, Rectangle2D.Double> chapterBounds = new LinkedHashMap<>();
		List<BranchConnector> branchConnectors = new ArrayList<>();
		Map<GearStage, double[]> stageSpan = new LinkedHashMap<>();

		List<PlacedGroup> orderedMainPath = new ArrayList<>();

		double cursorY = HEADER_HEIGHT + 24.0;

		for (int r = 0; r < rows.size(); r++)
		{
			List<GearGroup> row = rows.get(r);
			boolean leftToRight = (r % 2 == 0);

			// Compute max branch height above this row and max main box height
			double maxBranchH = 0;
			double maxMainH = 0;
			double[] slotSpanWidths = new double[row.size()];
			double rowTotalW = 0;

			for (int i = 0; i < row.size(); i++)
			{
				GearGroup g = row.get(i);
				double[] sz = boxSizes.get(g.getId());
				maxMainH = Math.max(maxMainH, sz[1]);
				double spanW = sz[0];

				List<GearGroup> brs = branchesByAnchor.getOrDefault(g.getId(), Collections.emptyList());
				if (!brs.isEmpty())
				{
					double brTotalW = 0;
					for (int b = 0; b < brs.size(); b++)
					{
						double[] bsz = boxSizes.get(brs.get(b).getId());
						maxBranchH = Math.max(maxBranchH, bsz[1] + 22.0); // room for floating badge label
						brTotalW += bsz[0];
						if (b > 0)
						{
							brTotalW += 16.0;
						}
					}
					spanW = Math.max(spanW, brTotalW);
				}
				slotSpanWidths[i] = spanW;
				rowTotalW += spanW;
				if (i > 0)
				{
					rowTotalW += GROUP_GAP_X;
				}
			}

			double rowTopY = cursorY;
			double mainCenterY = cursorY + (maxBranchH > 0 ? maxBranchH + BRANCH_GAP_Y : 0) + (maxMainH / 2.0);

			// Center row horizontally (or keep flush left-to-right symmetry)
			double startX = (totalWidth - rowTotalW) / 2.0;

			// Compute X center for each slot in visual left-to-right order, then map to serpentine traversal order
			double[] slotCenterX = new double[row.size()];
			double cx = startX;
			for (int i = 0; i < row.size(); i++)
			{
				int logicalIdx = leftToRight ? i : (row.size() - 1 - i);
				slotCenterX[logicalIdx] = cx + slotSpanWidths[logicalIdx] / 2.0;
				cx += slotSpanWidths[logicalIdx] + GROUP_GAP_X;
			}

			for (int i = 0; i < row.size(); i++)
			{
				GearGroup g = row.get(i);
				double[] sz = boxSizes.get(g.getId());
				double gx = slotCenterX[i] - sz[0] / 2.0;
				double gy = mainCenterY - sz[1] / 2.0;

				PlacedGroup pg = placeGroup(g, gx, gy, sz[0], sz[1], r, leftToRight, spriteSize, slotW, slotH, groupHeaderH);
				placedGroups.add(pg);
				orderedMainPath.add(pg);
				recordNodesAndChapters(pg, placedNodesById, chapterBounds);
				updateStageSpan(stageSpan, g.getStage(), rowTopY - 12.0, mainCenterY + maxMainH / 2.0 + 18.0);

				// Place any branches anchored to this main group directly above it
				List<GearGroup> brs = branchesByAnchor.getOrDefault(g.getId(), Collections.emptyList());
				if (!brs.isEmpty())
				{
					double brTotalW = 0;
					for (int b = 0; b < brs.size(); b++)
					{
						brTotalW += boxSizes.get(brs.get(b).getId())[0];
						if (b > 0)
						{
							brTotalW += 16.0;
						}
					}
					double bx = slotCenterX[i] - brTotalW / 2.0;
					for (GearGroup br : brs)
					{
						double[] bsz = boxSizes.get(br.getId());
						double by = gy - BRANCH_GAP_Y - bsz[1];
						PlacedGroup pbr = placeGroup(br, bx, by, bsz[0], bsz[1], r, leftToRight, spriteSize, slotW, slotH, groupHeaderH);
						placedGroups.add(pbr);
						recordNodesAndChapters(pbr, placedNodesById, chapterBounds);

						Point2D.Double fromPt = new Point2D.Double(
							Math.max(gx + 14.0, Math.min(gx + sz[0] - 14.0, bx + bsz[0] / 2.0)),
							gy
						);
						Point2D.Double toPt = new Point2D.Double(bx + bsz[0] / 2.0, by + bsz[1]);
						branchConnectors.add(new BranchConnector(br.getBranchType(), fromPt, toPt, br.getBadgeLabel()));
						bx += bsz[0] + 16.0;
					}
				}
			}

			cursorY = mainCenterY + (maxMainH / 2.0) + ROW_GAP_Y;
		}

		// Build continuous smooth serpentine Path2D connecting all main groups in order
		Path2D.Double path = new Path2D.Double();
		Point2D.Double startPt = null;
		Point2D.Double endPt = null;

		if (!orderedMainPath.isEmpty())
		{
			PlacedGroup first = orderedMainPath.get(0);
			double startX = first.getBounds().getMinX() - 44.0;
			double startY = first.getBounds().getCenterY();
			startPt = new Point2D.Double(startX, startY);
			path.moveTo(startX, startY);
			path.lineTo(first.getBounds().getCenterX(), first.getBounds().getCenterY());

			for (int i = 0; i < orderedMainPath.size() - 1; i++)
			{
				PlacedGroup a = orderedMainPath.get(i);
				PlacedGroup b = orderedMainPath.get(i + 1);
				if (a.getRowIndex() == b.getRowIndex())
				{
					path.lineTo(b.getBounds().getCenterX(), b.getBounds().getCenterY());
				}
				else
				{
					// Smooth S-curve semicircular U-turn at row edge (matching classic OSRS roadmap!)
					double ax = a.isRowLeftToRight() ? a.getBounds().getMaxX() : a.getBounds().getMinX();
					double ay = a.getBounds().getCenterY();
					double bx = b.isRowLeftToRight() ? b.getBounds().getMinX() : b.getBounds().getMaxX();
					double by = b.getBounds().getCenterY();
					double turnX = a.isRowLeftToRight()
						? (Math.max(ax, bx) + 64.0)
						: (Math.min(ax, bx) - 64.0);
					double midY = (ay + by) / 2.0;

					path.lineTo(ax, ay);
					path.curveTo(turnX, ay, turnX, midY, turnX, midY);
					path.curveTo(turnX, by, bx, by, b.getBounds().getCenterX(), by);
				}
			}

			PlacedGroup last = orderedMainPath.get(orderedMainPath.size() - 1);
			double endX = last.getBounds().getCenterX();
			double endY = last.getBounds().getMaxY() + 34.0;
			path.lineTo(endX, endY);
			endPt = new Point2D.Double(endX, endY);
		}

		double legendY = cursorY + 12.0;
		Rectangle2D.Double legendBounds = new Rectangle2D.Double(40.0, legendY, totalWidth - 80.0, FOOTER_LEGEND_HEIGHT - 16.0);
		double totalHeight = legendY + FOOTER_LEGEND_HEIGHT + 12.0;

		List<StageZone> zones = new ArrayList<>();
		for (Map.Entry<GearStage, double[]> e : stageSpan.entrySet())
		{
			zones.add(new StageZone(e.getKey(), e.getValue()[0], e.getValue()[1]));
		}

		return new LayoutResult(
			totalWidth,
			totalHeight,
			Collections.unmodifiableList(placedGroups),
			Collections.unmodifiableMap(placedNodesById),
			Collections.unmodifiableMap(chapterBounds),
			Collections.unmodifiableList(zones),
			path,
			startPt,
			endPt,
			Collections.unmodifiableList(branchConnectors),
			legendBounds
		);
	}

	private static double[] measureGroup(int itemCount, double slotW, double slotH, double headerH)
	{
		int cols;
		if (itemCount <= 3)
		{
			cols = Math.max(1, itemCount);
		}
		else if (itemCount == 4)
		{
			cols = 2;
		}
		else
		{
			cols = 3;
		}
		int rows = (int) Math.ceil(itemCount / (double) cols);
		double w = GROUP_PAD_X * 2.0 + cols * slotW + Math.max(0, cols - 1) * SLOT_GAP;
		double h = headerH + rows * slotH + Math.max(0, rows - 1) * SLOT_GAP + GROUP_PAD_BOTTOM;
		return new double[]{ Math.max(w, 96.0), h };
	}

	private static PlacedGroup placeGroup(
		GearGroup group,
		double gx,
		double gy,
		double gw,
		double gh,
		int rowIndex,
		boolean leftToRight,
		int spriteSize,
		double slotW,
		double slotH,
		double headerH)
	{
		int count = group.getNodes().size();
		int cols = count <= 3 ? Math.max(1, count) : (count == 4 ? 2 : 3);
		double gridW = cols * slotW + Math.max(0, cols - 1) * SLOT_GAP;
		double startX = gx + (gw - gridW) / 2.0;
		double startY = gy + headerH;

		List<PlacedNode> placed = new ArrayList<>(count);
		for (int i = 0; i < count; i++)
		{
			int c = i % cols;
			int r = i / cols;
			double sx = startX + c * (slotW + SLOT_GAP);
			double sy = startY + r * (slotH + SLOT_GAP);
			Rectangle2D.Double slotRect = new Rectangle2D.Double(sx, sy, slotW, slotH);
			double imgX = sx + (slotW - spriteSize) / 2.0;
			double imgY = sy + 6.0;
			Rectangle2D.Double spriteRect = new Rectangle2D.Double(imgX, imgY, spriteSize, spriteSize);
			placed.add(new PlacedNode(group.getNodes().get(i), group.getId(), slotRect, spriteRect));
		}

		return new PlacedGroup(group, new Rectangle2D.Double(gx, gy, gw, gh), rowIndex, leftToRight, Collections.unmodifiableList(placed));
	}

	private static void recordNodesAndChapters(
		PlacedGroup pg,
		Map<String, PlacedNode> byId,
		Map<Integer, Rectangle2D.Double> chapterBounds)
	{
		for (PlacedNode pn : pg.getPlacedNodes())
		{
			byId.put(pn.getNode().getId(), pn);
			int ch = pn.getNode().getChapterNumber();
			Rectangle2D.Double existing = chapterBounds.get(ch);
			if (existing == null)
			{
				chapterBounds.put(ch, new Rectangle2D.Double(
					pg.getBounds().x, pg.getBounds().y, pg.getBounds().width, pg.getBounds().height));
			}
			else
			{
				Rectangle2D union = existing.createUnion(pg.getBounds());
				chapterBounds.put(ch, new Rectangle2D.Double(union.getX(), union.getY(), union.getWidth(), union.getHeight()));
			}
		}
	}

	private static void updateStageSpan(Map<GearStage, double[]> map, GearStage stage, double top, double bottom)
	{
		double[] existing = map.get(stage);
		if (existing == null)
		{
			map.put(stage, new double[]{ top, bottom });
		}
		else
		{
			existing[0] = Math.min(existing[0], top);
			existing[1] = Math.max(existing[1], bottom);
		}
	}

	private static LayoutResult emptyLayout()
	{
		return new LayoutResult(
			800, 420,
			Collections.emptyList(),
			Collections.emptyMap(),
			Collections.emptyMap(),
			Collections.emptyList(),
			new Path2D.Double(),
			null,
			null,
			Collections.emptyList(),
			new Rectangle2D.Double(40, 340, 720, 56)
		);
	}

	private static final class SetOfIds
	{
		private final Map<String, Boolean> map = new HashMap<>();

		SetOfIds(List<GearGroup> groups)
		{
			for (GearGroup g : groups)
			{
				map.put(g.getId(), Boolean.TRUE);
			}
		}

		boolean contains(String id)
		{
			return map.containsKey(id);
		}
	}
}
