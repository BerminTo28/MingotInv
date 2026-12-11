
    public class ColumnDef {

        final String table;
        final String name;
        final String type;
        final String defaultValue;
        final boolean nullable;

        ColumnDef(
                String table,
                String name,
                String type,
                String defaultValue,
                boolean nullable) {

            this.table = table;
            this.name = name;
            this.type = type;
            this.defaultValue = defaultValue;
            this.nullable = nullable;
        }
    }