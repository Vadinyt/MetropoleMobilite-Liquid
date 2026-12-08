// SPDX-License-Identifier: GPL-3.0-only
package io.github.vadinyt.metropoleliquid;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.Set;
import de.robv.android.xposed.XposedHelpers;

/** Layout-specific native presentation changes only. Never traverse a WebView. */
final class ThemeViews {
    private static final int BG=0xff101218,CARD=0xff20242c,TEXT=0xfff5f5f7,MUTED=0xffb9c0cb,ACCENT=0xffff9258;
    private static final Set<String> NAMES=Set.of(
        "home_bottom_sheet_fragment","home_bottom_sheet_item_unset_favorite","home_bottom_sheet_item_favorite",
        "line_stop_points_direction_fragment","line_stops_fragment","schedules_timesheet_fragment","timesheet_item_view",
        "timesheet_schedules_columns_legend_item_view","layout_stop_point_direction","nextdepartures_fragment",
        "next_departures_direction_section_item","next_departures_direction_time_item","next_departures_timesboard_item_v2",
        "disruptions_boards_fragment","disruptions_states_subnetwork_section_item","disruption_detail_fragment",
        "line_disruptions_v2_fragment","settings_fragment","settings_item_default","settings_item_switch","settings_item_header",
        "settings_item_switch_value","settings_item_value","settings_item_icon_value","favorite_next_departures_no_favorites_layout",
        "favorite_no_favorite_layout","search_activity","search_item_place","search_item_header","search_item_no_results","search_item_user_position","search_item_search_map","generic_map_fragment","line_disruptions_disruption_item","accountforwardmenu_fragment","around_me_bottom_sheet_fragment","around_me_bottom_sheet_item_category_mode","around_me_bottom_sheet_item_category_recycler_view","around_me_bottom_sheet_item_line_stop_area","around_me_bottom_sheet_item_line_stop_point","around_me_bottom_sheet_item_bike_sharing_station","around_me_bottom_sheet_item_point_of_sale","around_me_bottom_sheet_item_park","around_me_bottom_sheet_item_park_and_ride","around_me_bottom_sheet_item_point_of_interest","proximity_v2_search_bar","around_me_bottom_sheet_item_more_infos",
        "home_fragment","route_fragment","route_tab_layout","result_fragment","result_item",
        "result_item_default_layout","result_item_separator_image","result_item_section","result_item_error",
        "trip_results_v2_item_journey","around_me_detail_bottom_sheet_fragment","bottom_sheet_detail_modular",
        "bottom_sheet_detail_line_info","detail_secondary_button_layout");
    static boolean supports(String name){return NAMES.contains(name);}
    private static View id(View v,int id){return Entry.hostView(v,id);}
    private static void surface(View v,int color){
        if(v==null)return;
        if(v.getBackgroundTintList()!=null)v.setBackgroundTintList(null);
        Drawable old=v.getBackground();
        if(!(old instanceof ColorDrawable)||((ColorDrawable)old).getColor()!=color)v.setBackgroundColor(color);
    }
    private static void surfaces(View root,int color,int... ids){for(int n:ids)surface(id(root,n),color);}
    private static void text(View root,int color,int... ids){
        for(int n:ids){View v=id(root,n);if(v instanceof TextView){TextView t=(TextView)v;if(t.getCurrentTextColor()!=color)t.setTextColor(color);}}
    }
    private static boolean neutralDark(int color){int r=Color.red(color),g=Color.green(color),b=Color.blue(color);
        return Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))<28&&Math.max(r,Math.max(g,b))<170;}
    private static void readable(View v){
        if(v instanceof android.webkit.WebView)return;
        if(v instanceof TextView&&!(v instanceof Button)){
            TextView t=(TextView)v;if(neutralDark(t.getCurrentTextColor()))t.setTextColor(TEXT);
        }
        if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++)readable(group.getChildAt(i));}
    }
    private static void neutralSurface(View v){
        if(v==null||v instanceof android.webkit.WebView)return;
        Drawable bg=v.getBackground();
        if(bg instanceof ColorDrawable){
            int c=((ColorDrawable)bg).getColor();
            if(Color.alpha(c)>240&&Color.red(c)>220&&Color.green(c)>220&&Color.blue(c)>220)surface(v,CARD);
        }
        if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++)neutralSurface(group.getChildAt(i));}
    }
    private static boolean containsEmbeddedContent(View v){
        if(v instanceof android.webkit.WebView || v.getClass().getName().startsWith("androidx.compose."))return true;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(containsEmbeddedContent(g.getChildAt(i)))return true;}
        return false;
    }
    private static void accentRealtime(View root){
        View departure=id(root,0x7f0a083d);
        if(departure==null)return;
        View label=id(departure,0x7f0a07ca);
        if(label instanceof TextView){
            TextView t=(TextView)label;int c=t.getCurrentTextColor();
            if(Color.green(c)>Color.red(c)+20 && Color.green(c)>Color.blue(c)+15 && Color.green(c)<185)
                t.setTextColor(0xff70dda1);
        }
        View indicator=id(departure,0x7f0a07a9);
        if(indicator instanceof ImageView && indicator.isShown()){
            ImageView image=(ImageView)indicator;
            ColorStateList colors=image.getImageTintList();
            if(colors!=null){int c=colors.getColorForState(image.getDrawableState(),colors.getDefaultColor());
                if(Color.green(c)>Color.red(c)+20 && Color.green(c)>Color.blue(c)+15 && Color.green(c)<185)
                    image.setImageTintList(ColorStateList.valueOf(0xff70dda1));
            }
        }
    }
    private static void alertCard(View v){
        if(v==null||containsEmbeddedContent(v))return;
        rounded(v,CARD,14);neutralSurface(v);readable(v);
    }
    private static void materialCard(View v,int color,float radius){
        if(v==null||!v.getClass().getName().endsWith("MaterialCardView"))return;
        ColorStateList current=(ColorStateList)XposedHelpers.callMethod(v,"getCardBackgroundColor");
        if(current==null||current.getDefaultColor()!=color)XposedHelpers.callMethod(v,"setCardBackgroundColor",color);
        float px=radius*v.getResources().getDisplayMetrics().density;
        Object old=XposedHelpers.callMethod(v,"getRadius");
        if(!(old instanceof Float)||Math.abs((Float)old-px)>0.1f)XposedHelpers.callMethod(v,"setRadius",px);
    }
    private static void rounded(View v,int color,float dp){
        if(v==null)return;
        int l=v.getPaddingLeft(),t=v.getPaddingTop(),r=v.getPaddingRight(),b=v.getPaddingBottom();
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp*v.getResources().getDisplayMetrics().density);
        v.setBackgroundTintList(null);v.setBackground(d);v.setPadding(l,t,r,b);
    }
    private static void glassSurface(View view,String label){
        if(view==null||XposedHelpers.getAdditionalInstanceField(view,"liquidSecondary")!=null)return;
        XposedHelpers.setAdditionalInstanceField(view,"liquidSecondary",Boolean.TRUE);
        Drawable glass=new HomeNavGlass(view,false,label);
        int l=view.getPaddingLeft(),t=view.getPaddingTop(),r=view.getPaddingRight(),b=view.getPaddingBottom();
        view.setBackgroundTintList(null);view.setBackground(glass);view.setPadding(l,t,r,b);
        Entry.observe(view,()->{if(view.getBackground()!=glass){view.setBackgroundTintList(null);view.setBackground(glass);view.setPadding(l,t,r,b);}});
    }
    private static void button(View root,int id){
        View v=id(root,id);if(!(v instanceof Button))return;
        Button b=(Button)v;b.setTextColor(TEXT);b.setBackgroundTintList(ColorStateList.valueOf(0xff303641));
        if(b.getClass().getName().endsWith("MaterialButton"))XposedHelpers.callMethod(b,"setCornerRadius",Math.round(16*b.getResources().getDisplayMetrics().density));
    }
    private static void search(View root){
        View v=id(root,0x7f0a06ec);if(v==null)return;
        rounded(v,CARD,14);readable(v);
        if(v instanceof ViewGroup)searchHints(v);
    }
    private static void searchHints(View v){
        if(v instanceof EditText){EditText e=(EditText)v;e.setTextColor(TEXT);e.setHintTextColor(MUTED);}
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)searchHints(g.getChildAt(i));}
    }
    private static final ColorStateList ACTION_TEXT=new ColorStateList(
        new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},
        new int[]{0xff858b96,TEXT});
    private static final ColorStateList ACTION_SURFACE=new ColorStateList(
        new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{android.R.attr.state_pressed},new int[]{}},
        new int[]{0xff252933,0xff444b58,0xff292f39});
    private static final ColorStateList ACTION_BORDER=ColorStateList.valueOf(0xff535c69);
    private static void detailAction(View v){
        if(!(v instanceof Button)||!v.getClass().getName().endsWith("MaterialButton"))return;
        Button b=(Button)v;
        if(!ACTION_TEXT.equals(b.getTextColors()))b.setTextColor(ACTION_TEXT);
        if(!ACTION_SURFACE.equals(b.getBackgroundTintList()))b.setBackgroundTintList(ACTION_SURFACE);
        if(!ACTION_BORDER.equals(XposedHelpers.callMethod(b,"getStrokeColor")))
            XposedHelpers.callMethod(b,"setStrokeColor",ACTION_BORDER);
        int radius=Math.round(16*b.getResources().getDisplayMetrics().density);
        if(!Integer.valueOf(radius).equals(XposedHelpers.callMethod(b,"getCornerRadius")))
            XposedHelpers.callMethod(b,"setCornerRadius",radius);
    }
    private static void neutralIcon(View v){
        if(!(v instanceof ImageView))return;
        ImageView image=(ImageView)v;
        ColorStateList tint=image.getImageTintList();
        if(tint!=null&&neutralDark(tint.getColorForState(image.getDrawableState(),tint.getDefaultColor())))
            image.setImageTintList(ColorStateList.valueOf(MUTED));
    }
    private static void routeRow(View root){
        text(root,TEXT,0x7f0a038f,0x7f0a038e,0x7f0a04e3,0x7f0a04e2,0x7f0a0744,0x7f0a02b6,
            0x7f0a091c,0x7f0a0158,0x7f0a0279,0x7f0a01a8,0x7f0a01ab);
        for(int i:new int[]{0x7f0a00b3,0x7f0a091e,0x7f0a015a,0x7f0a027a})neutralIcon(id(root,i));
        // Network badges, fare colors, disruption and realtime indicators are untouched.
    }
    private static void applyPersistent(View root,Runnable action){
        action.run();Entry.observe(root,action);
    }
    static void apply(String name,View root){
        if(!supports(name))return;
        switch(name){
            case "home_fragment":
                // Verified home_fragment.xml: do not touch the map or the other sheets.
                applyPersistent(root,()->{
                    materialCard(id(root,0x7f0a024b),BG,22);
                    materialCard(id(root,0x7f0a024d),0xff737b89,3);
                });
                MapHeaderGlass.attachDetailAction(root);
                break;
            case "route_fragment":
                applyPersistent(root,()->{
                    surfaces(root,BG,0x7f0a07aa,0x7f0a00c3,0x7f0a090c);
                    surfaces(root,0xff333944,0x7f0a0280,0x7f0a027e,0x7f0a0287);
                    text(root,TEXT,0x7f0a02d5);
                });
                android.util.Log.i("MetropoleLiquid","ROUTE_RESULTS_THEME_READY");
                break;
            case "route_tab_layout":
                applyPersistent(root,()->{
                    text(root,TEXT,0x7f0a08ea);
                    neutralIcon(id(root,0x7f0a03ab));
                });
                break;
            case "result_fragment":
                applyPersistent(root,()->{
                    surface(root,BG);surfaces(root,BG,0x7f0a0676);
                    text(root,TEXT,0x7f0a02d5);
                });
                break;
            case "result_item":
                rounded(root,CARD,14);
                applyPersistent(root,()->routeRow(root));
                break;
            case "result_item_default_layout":
                applyPersistent(root,()->{
                    text(root,TEXT,0x7f0a04f1);text(root,MUTED,0x7f0a020a);
                });
                break;
            case "result_item_separator_image":
                neutralIcon(root);break;
            case "result_item_section":
            case "result_item_error":
                surface(root,BG);text(root,TEXT,0x7f0a036c,0x7f0a0062);break;
            case "trip_results_v2_item_journey":
                rounded(root,CARD,14);
                applyPersistent(root,()->text(root,TEXT,0x7f0a089d,0x7f0a0895,0x7f0a089a,
                    0x7f0a0899,0x7f0a089b,0x7f0a089c));
                break;
            case "around_me_detail_bottom_sheet_fragment":
                applyPersistent(root,()->surface(root,BG));
                android.util.Log.i("MetropoleLiquid","STOP_DETAIL_THEME_READY");
                break;
            case "bottom_sheet_detail_modular":
                applyPersistent(root,()->{
                    materialCard(root,BG,0);
                    text(root,TEXT,0x7f0a084b);
                    text(root,MUTED,0x7f0a08b8,0x7f0a0279,0x7f0a0073,0x7f0a0239);
                    surfaces(root,0xff373e49,0x7f0a036d,0x7f0a06f7);
                });
                break;
            case "bottom_sheet_detail_line_info":
                applyPersistent(root,()->text(root,TEXT,0x7f0a045f,0x7f0a06fd));
                break;
            case "detail_secondary_button_layout":
                applyPersistent(root,()->detailAction(root));break;
            case "home_bottom_sheet_fragment":
                // Transparent original underlay; leave the active MapGlass drawable intact.
                surface(root,Color.TRANSPARENT);
                surfaces(root,Color.TRANSPARENT,0x7f0a0110,0x7f0a010f);
                Entry.observe(root,()->surfaces(root,Color.TRANSPARENT,0x7f0a0110,0x7f0a010f));
                View search=id(root,0x7f0a034d);
                if(search!=null&&search.getClass().getName().endsWith("MaterialCardView")){
                    XposedHelpers.callMethod(search,"setCardBackgroundColor",CARD);
                    XposedHelpers.callMethod(search,"setRadius",18f*search.getResources().getDisplayMetrics().density);
                }
                if(search!=null&&search.getClass().getName().endsWith("MaterialCardView")){
                    XposedHelpers.callMethod(search,"setCardBackgroundColor",Color.TRANSPARENT);
                    View inner=id(search,0x7f0a0402);
                    glassSurface(inner,"SEARCH");
                    Entry.observe(search,()->materialCard(search,Color.TRANSPARENT,22));
                }
                surfaces(root,Color.TRANSPARENT,0x7f0a084b);
                text(root,TEXT,0x7f0a084b);
                break;
            case "home_bottom_sheet_item_unset_favorite":
            case "home_bottom_sheet_item_favorite":
                // Paint the actual row, not just its labels. Keep native click handling.
                glassSurface(root,"FAVORITE");
                text(root,TEXT,0x7f0a0404,0x7f0a0406);
                text(root,MUTED,0x7f0a0405);
                Entry.observe(root,()->{
                    text(root,TEXT,0x7f0a0404,0x7f0a0406);
                    text(root,MUTED,0x7f0a0405);
                });
                button(root,0x7f0a0069);
                View favoriteButton=id(root,0x7f0a0069);
                if(favoriteButton instanceof Button){
                    Button b=(Button)favoriteButton;
                    b.setBackgroundTintList(ColorStateList.valueOf(0xff303641));
                    if(b.getClass().getName().endsWith("MaterialButton")){
                        XposedHelpers.callMethod(b,"setCornerRadius",Math.round(16*root.getResources().getDisplayMetrics().density));
                        XposedHelpers.callMethod(b,"setStrokeColor",ColorStateList.valueOf(0xff59616d));
                    }
                }
                break;
            case "around_me_bottom_sheet_fragment":
                rounded(root,BG,18);surfaces(root,BG,0x7f0a00a6);text(root,MUTED,0x7f0a00a5);
                // The home layout contains a dedicated MaterialCardView for proximity.
                // Keep its native shape, behavior, clipping and drag handle.
                Entry.observe(root,()->{
                    android.view.ViewParent ancestor=root.getParent();
                    while(ancestor instanceof View){
                        View container=(View)ancestor;
                        if(id(container,0x7f0a00a1)==container
                            &&container.getClass().getName().endsWith("MaterialCardView")){
                            Object current=XposedHelpers.callMethod(container,"getCardBackgroundColor");
                            if(!(current instanceof ColorStateList)||((ColorStateList)current).getDefaultColor()!=BG)
                                XposedHelpers.callMethod(container,"setCardBackgroundColor",BG);
                            break;
                        }
                        ancestor=container.getParent();
                    }
                });
                break;
            case "around_me_bottom_sheet_item_more_infos":
                // Exact native footer: instruction and Open map button.
                Runnable footer=()->{
                    materialCard(root,CARD,12);
                    text(root,MUTED,0x7f0a084b);
                    View action=id(root,0x7f0a05c7);
                    if(action instanceof Button && action.getClass().getName().endsWith("MaterialButton")){
                        Button b=(Button)action;
                        ColorStateList fg=new ColorStateList(new int[][]{
                            new int[]{-android.R.attr.state_enabled},new int[]{}
                        },new int[]{0xff89919d,ACCENT});
                        ColorStateList tint=ColorStateList.valueOf(0xff303641);
                        ColorStateList stroke=ColorStateList.valueOf(0xff59616d);
                        if(!fg.equals(b.getTextColors()))b.setTextColor(fg);
                        if(!tint.equals(b.getBackgroundTintList()))b.setBackgroundTintList(tint);
                        if(!stroke.equals(XposedHelpers.callMethod(b,"getStrokeColor")))
                            XposedHelpers.callMethod(b,"setStrokeColor",stroke);
                        int radius=Math.round(16*b.getResources().getDisplayMetrics().density);
                        if(!Integer.valueOf(radius).equals(XposedHelpers.callMethod(b,"getCornerRadius")))
                            XposedHelpers.callMethod(b,"setCornerRadius",radius);
                    }
                };
                footer.run();Entry.observe(root,footer);
                android.util.Log.i("MetropoleLiquid","PROXIMITY_FOOTER_STYLED");
                break;
            case "around_me_bottom_sheet_item_category_mode":
                surface(root,BG);text(root,TEXT,0x7f0a00a9);break;
            case "around_me_bottom_sheet_item_category_recycler_view":
                surface(root,BG);surfaces(root,BG,0x7f0a016f);
                surfaces(root,0xff303641,0x7f0a027e);break;
            case "around_me_bottom_sheet_item_line_stop_area":
            case "around_me_bottom_sheet_item_line_stop_point":
            case "around_me_bottom_sheet_item_bike_sharing_station":
            case "around_me_bottom_sheet_item_point_of_sale":
            case "around_me_bottom_sheet_item_park":
            case "around_me_bottom_sheet_item_park_and_ride":
            case "around_me_bottom_sheet_item_point_of_interest":
                materialCard(root,CARD,12);
                text(root,TEXT,0x7f0a084b,0x7f0a00e5,0x7f0a0740);
                text(root,MUTED,0x7f0a0239,0x7f0a0279);
                surfaces(root,0xff303641,0x7f0a027e);
                Entry.observe(root,()->{
                    materialCard(root,CARD,12);
                    text(root,TEXT,0x7f0a084b);
                    text(root,MUTED,0x7f0a0239,0x7f0a0279);
                });break;
            case "proximity_v2_search_bar":
                MapHeaderGlass.attach(root,false);
                break;
            case "search_activity":
                surface(root,BG);surfaces(root,BG,0x7f0a06d5,0x7f0a06d8,0x7f0a06dd,0x7f0a02d0);
                View inputCard=id(root,0x7f0a06d7);
                if(inputCard!=null&&inputCard.getClass().getName().endsWith("MaterialCardView")){
                    XposedHelpers.callMethod(inputCard,"setCardBackgroundColor",CARD);
                    XposedHelpers.callMethod(inputCard,"setRadius",18f*inputCard.getResources().getDisplayMetrics().density);
                }
                text(root,TEXT,0x7f0a0866,0x7f0a02d5);searchHints(root);
                Entry.observe(root,()->{
                    WindowInsetsController c=root.getWindowInsetsController();
                    if(c!=null&&(c.getSystemBarsAppearance()&WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS)!=0)
                        c.setSystemBarsAppearance(0,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                });break;
            case "search_item_place":
            case "search_item_user_position":
            case "search_item_search_map":
            case "search_item_header":
            case "search_item_no_results":
                surface(root,BG);text(root,TEXT,0x7f0a084b);
                text(root,MUTED,0x7f0a0239,0x7f0a04db);
                surfaces(root,0xff303641,0x7f0a027e);break;
            case "line_stop_points_direction_fragment":
            case "line_stops_fragment":
                surface(root,BG);surfaces(root,BG,0x7f0a0376,0x7f0a06e4,0x7f0a0477,0x7f0a067c,0x7f0a0787);
                search(root);text(root,TEXT,0x7f0a02d5);break;
            case "layout_stop_point_direction":
                rounded(root,0xff303641,16);text(root,TEXT,0x7f0a0425,0x7f0a07e1);
                surfaces(root,Color.TRANSPARENT,0x7f0a0140);break;
            case "schedules_timesheet_fragment":
                surface(root,BG);surfaces(root,BG,0x7f0a0439,0x7f0a0370,0x7f0a06d0,0x7f0a07b1,0x7f0a07b0);
                                rounded(id(root,0x7f0a0242),CARD,12);
                text(root,TEXT,0x7f0a0257,0x7f0a0240,0x7f0a030b,0x7f0a02d7);
                // The displayed timetable date is 0x7f0a0217, inside a separate LinearLayout.
                View date=id(root,0x7f0a0217);
                if(date instanceof TextView && date.getParent() instanceof LinearLayout){
                    View dateRow=(View)date.getParent();
                    rounded(dateRow,CARD,12);
                    ((TextView)date).setTextColor(TEXT);
                    Entry.observe(dateRow,()->{
                        dateRow.setBackgroundTintList(ColorStateList.valueOf(CARD));
                        TextView label=(TextView)date;
                        if(label.getCurrentTextColor()!=TEXT)label.setTextColor(TEXT);
                    });
                }
                Entry.observe(root,()->{View table=id(root,0x7f0a06d0);neutralSurface(table);if(table!=null)readable(table);});
                break;
            case "timesheet_item_view":
                surface(root,CARD);text(root,ACCENT,0x7f0a030a);
                Entry.observe(root,()->{neutralSurface(root);readable(root);});break;
            case "timesheet_schedules_columns_legend_item_view":
                surface(root,BG);readable(root);break;
            case "nextdepartures_fragment":
                surface(root,BG);surfaces(root,BG,0x7f0a01ee,0x7f0a0475,0x7f0a067c,0x7f0a0694);button(root,0x7f0a008a);
                text(root,TEXT,0x7f0a0607);break;
            case "next_departures_direction_section_item":
                surface(root,BG);text(root,TEXT,0x7f0a056f);break;
            case "next_departures_direction_time_item":
                if(root.getClass().getName().endsWith("CardView"))XposedHelpers.callMethod(root,"setCardBackgroundColor",CARD);
                text(root,TEXT,0x7f0a0259,0x7f0a0245);
                Entry.observe(root,()->{readable(root);accentRealtime(root);});break;
            case "next_departures_timesboard_item_v2":
                surface(root,CARD);Entry.observe(root,()->readable(root));break;
            case "disruptions_boards_fragment":
                // Do not alter the Compose control itself; theme its native container only.
                surface(root,BG);surfaces(root,BG,0x7f0a020b,0x7f0a067c,0x7f0a0676);
                surfaces(root,0xff303641,0x7f0a070a);
                // The original layout also contains a separate anonymous 4dp shadow drawable.
                if(root instanceof ViewGroup){
                    ViewGroup g=(ViewGroup)root;
                    for(int i=0;i<g.getChildCount();i++){
                        View child=g.getChildAt(i);
                        if(child.getClass()==View.class&&child.getId()==View.NO_ID&&child.getLayoutParams()!=null
                            &&child.getLayoutParams().height>0&&child.getLayoutParams().height<=Math.round(4.5f*root.getResources().getDisplayMetrics().density))
                            surface(child,Color.TRANSPARENT);
                    }
                }
                break;
            case "disruptions_states_subnetwork_section_item":
                surface(root,BG);text(root,TEXT,0x7f0a07fa,0x7f0a07fb);break;
            case "disruption_detail_fragment":
                // Preserve native alert content and its WebView; only outer gutter.
                surface(root,BG);
                if(root instanceof ViewGroup&&((ViewGroup)root).getChildCount()>0)surface(((ViewGroup)root).getChildAt(0),BG);
                View detail=id(root,0x7f0a0464);
                if(detail!=null)detail.post(()->{if(detail.isAttachedToWindow())alertCard(detail);});
                break;
            case "line_disruptions_disruption_item":
                root.post(()->{if(root.isAttachedToWindow())alertCard(root);});break;
            case "generic_map_fragment":
                // Only the native map control strip, never the map rendering surface.
                surfaces(root,CARD,0x7f0a0067);
                break;
            case "accountforwardmenu_fragment":
                // Preserve the logo and native account menu rows, no authentication changes.
                surface(root,BG);surfaces(root,BG,0x7f0a04d1,0x7f0a0751);
                // The logo is intentionally retained on its own light surface.
                View logo=id(root,0x7f0a0926);if(logo!=null)rounded(logo,0xfff5f5f7,14);
                android.util.Log.i("MetropoleLiquid","ACCOUNT_MENU_NATIVE_LAYOUT");
                break;
            case "line_disruptions_v2_fragment":
                surface(root,BG);surfaces(root,BG,0x7f0a01ee,0x7f0a067c,0x7f0a0678);text(root,TEXT,0x7f0a058d);break;
            case "settings_fragment":
                surface(root,BG);surfaces(root,BG,0x7f0a0676);break;
            case "settings_item_header":
                surface(root,BG);text(root,MUTED,0x7f0a084b);break;
            case "favorite_next_departures_no_favorites_layout":
            case "favorite_no_favorite_layout":
                surface(root,BG);readable(root);break;
            default:
                if(name.startsWith("settings_item_")){
                    rounded(root,CARD,10);text(root,TEXT,0x7f0a084b);text(root,MUTED,0x7f0a08ea);
                }
        }
    }
}
