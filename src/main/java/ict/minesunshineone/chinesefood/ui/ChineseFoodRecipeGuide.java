package ict.minesunshineone.chinesefood.ui;

import ict.minesunshineone.addons.ui.RecipeGuide;
import ict.minesunshineone.chinesefood.recipe.*;
import java.util.*;

public final class ChineseFoodRecipeGuide {
    private ChineseFoodRecipeGuide(){}
    public static List<RecipeGuide.Entry> entries(PickleJarRecipes pickles,FreezerRecipes freezers){
        var views=new ArrayList<RecipeGuide.Entry>();
        for(var recipe:pickles.recipes())views.add(new RecipeGuide.Entry(recipe.id(),"腌菜缸",
                recipe.ingredients().stream().map(choices->new RecipeGuide.Ingredient(choices,4)).toList(),recipe.result(),recipe.totalOutput(),
                List.of("每个原料槽需要4份，合上缸盖后发酵","发酵时间："+recipe.ticks()/20d+" 秒","成品数量："+recipe.totalOutput())));
        freezers.recipes().forEach((id,recipe)->views.add(new RecipeGuide.Entry(id.asString(),recipe.top()?"冰箱 · 冷藏室":"冰箱 · 冷冻室",
                List.of(new RecipeGuide.Ingredient(recipe.inputs(),1)),recipe.result(),1,
                List.of("整组转换，产物数量与投入一致","基础耗时："+recipe.baseTime()/20d+" 秒","每多1件原料增加0.5秒"))));
        return List.copyOf(views);
    }
}
