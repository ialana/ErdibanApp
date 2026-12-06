package net.eneiluj.moneybuster.model;

public class SectionItem implements Item {

    private String title;
    private String total;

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

    @Override
    public boolean isSection() {
        return true;
    }
}
