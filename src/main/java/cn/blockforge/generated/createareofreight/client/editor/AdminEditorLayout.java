// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.editor;

/**
 * Centralizes the editor's panel geometry and scrolling calculations.
 * Screen code supplies whether the left column has a secondary selector row.
 */
public final class AdminEditorLayout {
    public static final int LIST_X = 12;
    public static final int LIST_WIDTH = 238;
    public static final int LIST_ROW_HEIGHT = 24;
    public static final int FORM_X = 260;
    public static final int FORM_WIDTH = 408;
    public static final int FORM_ROW_HEIGHT = 31;
    public static final int PANEL_BOTTOM = 308;
    public static final int SCROLLBAR_WIDTH = 6;
    public static final int MAX_DROPDOWN_ROWS = 6;

    private final boolean secondarySelectorVisible;

    public AdminEditorLayout(boolean secondarySelectorVisible) {
        this.secondarySelectorVisible = secondarySelectorVisible;
    }

    public int searchY() {
        return secondarySelectorVisible ? 90 : 66;
    }

    public int listY() {
        return secondarySelectorVisible ? 116 : 92;
    }

    public int panelTop() {
        return listY() - 5;
    }

    public int panelHeight() {
        return PANEL_BOTTOM - panelTop();
    }

    public int listPanelWidth() {
        return LIST_WIDTH - 10;
    }

    public int listScrollbarX() {
        return LIST_X + listPanelWidth() - SCROLLBAR_WIDTH - 1;
    }

    public int listContentRight() {
        return listScrollbarX() - 2;
    }

    public int listHeight() {
        return PANEL_BOTTOM - listY() - 3;
    }

    public int visibleListRows() {
        return Math.max(1, listHeight() / LIST_ROW_HEIGHT);
    }

    public int formY() {
        return panelTop() + 11;
    }

    public int formTrackHeight() {
        return PANEL_BOTTOM - formY() - 5;
    }

    public int visibleFormRows() {
        return Math.max(1, formTrackHeight() / FORM_ROW_HEIGHT);
    }

    public static int scrollFromMouse(double mouseY, int trackY, int trackHeight, int total, int visible) {
        int maximum = Math.max(0, total - visible);
        if (maximum == 0) return 0;
        int thumb = Math.max(18, trackHeight * visible / total);
        double position = (mouseY - trackY - thumb / 2.0D) / Math.max(1.0D, trackHeight - thumb);
        return Math.max(0, Math.min(maximum, (int) Math.round(position * maximum)));
    }
}
