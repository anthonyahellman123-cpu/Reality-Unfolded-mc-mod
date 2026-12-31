package com.anthonyahellman.realityunfolded.client;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class GrimoireLayoutTest {
    @Test void scaledLayoutsStayDisjoint() {
        int[][] displays = {{1280,720},{1920,1080},{1920,2080},{2560,1440},
                {3440,1440},{3840,2160},{320,180},{320,240},{640,360}};
        int cases = 0;
        for (var display : displays) {
            for (int scale = 1; scale <= 10; scale++) {
                int width = (display[0]+scale-1)/scale, height = (display[1]+scale-1)/scale;
                if (width < 320 || height < 180) continue;
                for (boolean words : new boolean[]{false,true}) for (boolean details : new boolean[]{false,true}) {
                    for (var last : GrimoireLayout.Panel.values()) {
                        verify(width,height,words,details,last);
                        cases++;
                    }
                }
            }
        }
        assertTrue(cases > 300);
    }

    @Test void compactPanelsYieldToMostRecentlyOpenedPanel() {
        var w = GrimoireLayout.calculate(320,240,true,true,GrimoireLayout.Panel.WORDS);
        var d = GrimoireLayout.calculate(320,240,true,true,GrimoireLayout.Panel.DETAILS);
        assertTrue(w.words().visible());
        assertFalse(w.details().visible());
        assertTrue(d.details().visible());
        assertFalse(d.words().visible());
        assertTrue(w.canvas().w() >= 192);
        assertTrue(d.canvas().w() >= 192);
        var wide = GrimoireLayout.calculate(640,360,true,true,GrimoireLayout.Panel.WORDS);
        assertTrue(wide.words().visible() && wide.details().visible());
    }

    private static void verify(int w,int h,boolean words,boolean details,GrimoireLayout.Panel last) {
        var l = GrimoireLayout.calculate(w,h,words,details,last);
        var screen = new GrimoireLayout.Rect(0,0,w,h);
        checkGroup(screen,List.of(l.header(),l.words(),l.canvas(),l.details(),l.footer()));
        checkGroup(l.header(),Arrays.asList(l.headerButtons()));
        checkGroup(l.words(),List.of(l.search(),l.categories(),l.wordList()));
        checkGroup(l.details(),List.of(l.inspectorText(),l.parameter(),l.inspectorActions()));
        checkGroup(l.footer(),List.of(l.name(),l.revert(),l.save(),l.activate(),l.status(),l.slots()));
        var slots = java.util.stream.IntStream.range(0,8).mapToObj(i -> l.slot(i,8)).toList();
        checkGroup(l.slots(),slots);
        assertTrue(slots.stream().allMatch(s -> s.w() >= 30 && s.h() >= 16));
        assertTrue(l.canvas().w() >= 192 && l.canvas().h() >= 90);
        if(l.words().visible()) assertTrue(l.visibleRows() >= 2);
        assertTrue(l.name().visible() && l.revert().visible() && l.save().visible() && l.activate().visible());
        assertTrue(l.name().w() >= 100);
        assertTrue(l.revert().w() >= 40);
        assertTrue(l.headerButtons()[1].w() >= 28 && l.headerButtons()[6].w() >= 36);
        assertTrue(Arrays.stream(l.headerButtons()).allMatch(GrimoireLayout.Rect::visible));
    }

    private static void checkGroup(GrimoireLayout.Rect parent,List<GrimoireLayout.Rect> children) {
        for (int i=0;i<children.size();i++) {
            var a = children.get(i);
            assertTrue(a.x() >= parent.x() && a.y() >= parent.y()
                    && a.right() <= parent.right() && a.bottom() <= parent.bottom(), parent+" does not contain "+a);
            for (int j=i+1;j<children.size();j++)
                assertFalse(a.overlaps(children.get(j)), a+" overlaps "+children.get(j));
        }
    }
}
