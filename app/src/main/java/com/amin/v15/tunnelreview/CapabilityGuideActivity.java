package com.amin.v15.tunnelreview;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.*;

/** Offline guide: tapping a capability only expands text; no execution. */
public final class CapabilityGuideActivity extends Activity {
 static final String DETAIL_TAG="guide-detail";
 @Override protected void onCreate(Bundle b){
  super.onCreate(b);
  ScrollView scroll=new ScrollView(this);
  LinearLayout root=new LinearLayout(this);
  root.setOrientation(LinearLayout.VERTICAL);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
  int pad=(int)(16*getResources().getDisplayMetrics().density);root.setPadding(pad,pad,pad,pad);scroll.addView(root);setContentView(scroll);
  TextView title=new TextView(this);title.setText("قابلیت‌ها و راهنمای استفاده جارویس");title.setTextSize(23);root.addView(title);
  TextView intro=new TextView(this);intro.setText("روی هر قابلیت بزن تا کاربرد، روش استفاده، مثال و وضعیت آن را بخوانی. این فهرست بدون اینترنت کار می‌کند. خواندن راهنما هیچ فرمانی اجرا نمی‌کند. موارد آزمایشی یا هدف پروژه هنوز آماده فروش نیستند.");root.addView(intro);
  Button back=new Button(this);back.setText("بازگشت به صفحه اصلی");root.addView(back);back.setOnClickListener(v->finish());
  java.util.LinkedHashMap<String,java.util.List<CapabilityGuide.Item>> groups=new java.util.LinkedHashMap<>();
  for(var item:CapabilityGuide.ITEMS)groups.computeIfAbsent(item.category(),k->new java.util.ArrayList<>()).add(item);
  for(var group:groups.entrySet()){
   TextView heading=new TextView(this);heading.setText(group.getKey());heading.setTextSize(19);heading.setPadding(0,pad,0,0);root.addView(heading);
   for(var item:group.getValue()){
    Button button=new Button(this);button.setAllCaps(false);button.setText(item.title()+" — "+item.stage().label);button.setTag("guide-"+item.id());root.addView(button);
    TextView detail=new TextView(this);detail.setText(CapabilityGuide.detail(item));detail.setTextSize(16);detail.setTextIsSelectable(true);detail.setPadding(pad,pad,pad,pad);detail.setTag(DETAIL_TAG+"-"+item.id());detail.setVisibility(View.GONE);root.addView(detail);
    button.setOnClickListener(v->{boolean open=detail.getVisibility()!=View.VISIBLE;detail.setVisibility(open?View.VISIBLE:View.GONE);button.setContentDescription(item.title()+"؛ "+(open?"بستن توضیحات":"باز کردن توضیحات"));});
   }
  }
 }
}
