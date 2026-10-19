package bank.ui;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** A read-only table model that shows one object per row, one extractor function per column. */
public final class RowTableModel<T> extends AbstractTableModel {

    private final String[] names;
    private final List<Function<T, Object>> columns;
    private List<T> rows = new ArrayList<>();

    public RowTableModel(String[] names, List<Function<T, Object>> columns) {
        this.names = names;
        this.columns = columns;
    }

    public void setRows(List<T> newRows) {
        rows = new ArrayList<>(newRows);
        fireTableDataChanged();
    }

    public T rowAt(int index) {
        return rows.get(index);
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return names.length;
    }

    @Override
    public String getColumnName(int column) {
        return names[column];
    }

    @Override
    public Object getValueAt(int row, int column) {
        return columns.get(column).apply(rows.get(row));
    }
}
