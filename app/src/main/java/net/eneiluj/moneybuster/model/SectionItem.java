package net.eneiluj.moneybuster.model;

public class SectionItem implements Item {

    private String title;
    private String total;
    // Identifies the month across reloads ("<projectId>:yyyy-MM"), to remember if it is collapsed
    private String key;
    // Search results are never collapsed, so matches are not hidden
    private boolean alwaysExpanded;

    public SectionItem(String title) {
        this(title, null);
    }

    public SectionItem(String title, String total) {
        this.title = title;
        this.total = total;
    }

    public String geTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getTotal() {
        return total;
    }

    public void setTotal(String total) {
        this.total = total;
    }

    public String getKey() {
        return key == null ? title : key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public boolean isAlwaysExpanded() {
        return alwaysExpanded;
    }

    public void setAlwaysExpanded(boolean alwaysExpanded) {
        this.alwaysExpanded = alwaysExpanded;
    }

    @Override
    public boolean isSection() {
        return true;
    }
}
