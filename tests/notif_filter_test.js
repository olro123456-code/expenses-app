// Checks which notification texts count as payments. Run: node tests/notif_filter_test.js
const fs=require('fs');
const s=fs.readFileSync(process.argv[2] || 'app/src/main/assets/index.html','utf8');
function seg(a,b){const i=s.indexOf(a),j=s.indexOf(b,i);if(i<0||j<0)throw a;return s.slice(i,j);}
const code=seg('// ---- which notifications are payments ----','var notifSources = [], notifLog')+
 seg('// ---- reading a payment notification ----','function quickAdd(');
eval(code+';globalThis.L=looksLikePayment;globalThis.P=parseNotification;globalThis.S=sourceMessageOk;globalThis.C=isClaudeApp;');
const cases=[
 ['Max\nמקס: בוצעה עסקה בכרטיסך המסתיים ב-1234 בסך 85.90 ש"ח בוולט','com.google.android.apps.messaging',true],
 ['CAL\nאושרה עסקה ב-WOLT בסך 64.50 ₪ בכרטיס 5678','x',true],
 ['Wolt\n‏₪85.90 with Mastercard •••• 1234','com.google.android.apps.walletnfcrel',true],
 ['Wolt\n85,90 ₪ · Mastercard •••• 1234','com.google.android.apps.walletnfcrel',true],
 ['Wolt\nההזמנה שלך מבורגר סאלון בדרך! השליח יגיע בעוד 12 דקות','com.wolt.android',false],
 ['Wolt\nקבלו 30 ₪ הנחה על ההזמנה הבאה!','com.wolt.android',false],
 ['Wolt\nYour order total: ₪72.40','com.wolt.android',true],
 ['שחר\nבוא נשחק היום ב-8, שילמתי כבר','com.google.android.apps.messaging',false],
 ['Leumi\nיתרה בחשבון: 5,230.10 ₪','x',false],
 ['Isracard\nהעסקה בסך 120 ₪ נדחתה','x',false],
 ['bit\nדני שלח/ה לך בקשת תשלום על 50 ₪','x',false],
 ['bit\nקיבלת 200 ₪ מדני','x',false],
 ['Max\nקוד אימות: 482913. תשלום ב-Wolt','x',false],
 ['Electric\nחשבון החשמל לתשלום עד 15.12 בסך 340 ₪','x',false],
 ['Wolt\nהזמנת וולט: תשלום 99.00 ש״ח','x',true],
 ['AshdodMuni\nאשדודשירה 2026, מאחורי המילים יצא לדרך זו השנה ה־11.\nרוני סומק, תמר גלעדי,מורין נהדר, יעל קלו מור ועוד.\n13-28.12 | הספרייה העירונית ע"ש מאירהוף\nטעימה מהפסטיבל: https://tinyurl.com/mrxa6u8h\nלתוכנייה: https://tinyurl.com/38ehz4rz\nרכישה באתר |*6452| 20 ₪ בלבד למפגש.\nשלכם,\nד"ר יחיאל לסרי, ראש העיר\nלהסרה: https://bit.ly/2Lje6xY','com.samsung.android.messaging',false],
 ['Max\nבוצעה עסקה בכרטיסך המסתיים ב-1234 בסך 85.90 ש"ח בשופרסל. לפרטים: https://www.max.co.il','com.samsung.android.messaging',true],
 ['Isracard\nחויבת ב-120.00 ₪ באתר כרטיסים. לפרטים www.isracard.co.il','x',true],
 ['ביטוח\nשילמת יותר מדי? ביטוח רכב ב-99 ₪ בלבד! להסרה השב הסר','x',false],
 ['Shop\nTickets from just ₪20! Buy now https://x.co Reply STOP to opt out','com.samsung.android.messaging',false],
 ['Магазин\nБилеты всего за 50 ₪! Отписаться: https://x.co','x',false],
 ['Super\nרכישה ב-35.90 ₪ בסופר יודה','com.samsung.android.messaging',true],
];
let bad=0;
for(const [t,p,exp] of cases){const r=L(t,p),q=P(t);const ok=r===exp;if(!ok)bad++;console.log((ok?'OK ':'XX ')+r+' | amt='+q.amount+' merch='+JSON.stringify(q.merchant)+' inc='+q.refund+' | '+t.replace(/\n/g,' / '));}
console.log('source path:',S('Leumi\nזיכוי משכורת 12,345.67 ₪'),S('Max\nכרטיס 1234 בתאריך 12/05'),P('Max\nחיוב בכרטיס 1234 בתאריך 12/05 בסך 45').amount, P('הודעה 12.05.24 סכום לתשלום').amount);
const AS=cases[15][0];console.log('ad via chosen source:',S(AS));if(S(AS))bad++;
// a Claude chat message that mentions money is never recorded, a messenger is untouched
const CL='Claude\nДа, нашёл твоё фото от 14 декабря. Там реклама AshdodMuni: «20 ₪ בלבד למפגש».';
const cl=[[C('com.anthropic.claude','Claude'),true],[C('com.anthropic.claude',''),true],[C('x.y','Claude'),true],[C('com.whatsapp','WhatsApp'),false],[C('com.samsung.android.messaging','Messages'),false],[C('org.telegram.messenger','Telegram'),false]];
cl.forEach(([r,e],i)=>{if(r!==e){bad++;console.log('XX claude case',i);}});
console.log('claude cases ok:',cl.every(([r,e])=>r===e), '| text alone would pass:',L(CL,'com.anthropic.claude'));
console.log('bad',bad);
if (bad) process.exit(1);
