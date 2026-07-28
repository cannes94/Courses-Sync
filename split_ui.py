import re
import os

with open("app/src/main/java/com/example/ui/ShoppingListScreen.kt", "r") as f:
    content = f.read()

header, body = content.split("@Composable\nfun ShoppingItemRow(", 1)
body = "@Composable\nfun ShoppingItemRow(" + body

components = re.split(r'\n(?=@Composable\nfun )', body)

imports = []
for line in header.split('\n'):
    if line.startswith("import ") or line.startswith("package "):
        imports.append(line)

imports_str = '\n'.join(imports) + '\n\n'

os.makedirs("app/src/main/java/com/example/ui/components", exist_ok=True)

files = {
    "ShoppingItemRow.kt": ["ShoppingItemRow"],
    "AddItemDialog.kt": ["AddItemDialog"],
    "HistoryBottomSheet.kt": ["HistoryBottomSheet"],
    "ProductDetailsSheet.kt": ["ProductDetailsSheet", "NutrimentRow", "ChipItem", "NovaGroupBadge", "NutriscoreBadge"]
}

for filename, funcs in files.items():
    file_content = imports_str
    for comp in components:
        for func in funcs:
            if comp.startswith(f"@Composable\nfun {func}("):
                file_content += comp + "\n\n"
    
    with open(f"app/src/main/java/com/example/ui/components/{filename}", "w") as f:
        f.write(file_content)

# Now we rewrite ShoppingListScreen.kt to keep only its code + add imports to new components
new_shopping_list = header + "\n"

# We should add `import com.example.ui.components.*`
new_shopping_list = new_shopping_list.replace("package com.example.ui\n", "package com.example.ui\n\nimport com.example.ui.components.*\n")

with open("app/src/main/java/com/example/ui/ShoppingListScreen.kt", "w") as f:
    f.write(new_shopping_list)

