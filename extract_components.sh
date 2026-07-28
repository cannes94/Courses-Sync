#!/bin/bash
cat app/src/main/java/com/example/ui/ShoppingListScreen.kt | awk '
/^@Composable/ {
    if (match($0, /@Composable/)) {
        if (in_comp) print_comp()
        in_comp = 1
        comp = ""
    }
}
{
    if (in_comp) comp = comp $0 "\n"
}
END {
    if (in_comp) print_comp()
}
'
