package orsc;

/** Native stride frames. Base offsets 0 and 2 are opposite contacts, 1 is the passing pose. */
final class CitizenWalk extends CitizenArt {
    CitizenWalk(int sash) { super(sash); }

    @Override void draw(int frame,int part) {
        boolean reverse=frame>=18;
        int d=(frame-(reverse?15:0))/3;
        boolean pass=frame%3==1;
        if(part==0) {
            // Keep the fitted collar and shoulders. Only the lower sleeves travel with the forearms.
            super.draw(frame-frame%3,part);
            if(d==1)quarterSleeves(pass,reverse);
            else if(d==2)profileSleeve(pass,reverse);
            else if(d==3)rearSleeves(pass,reverse);
            else straightSleeves(pass,d==4);
        } else if(part==1) {
            gaiters(d,pass);
            skirt(d,pass,reverse);
        } else shoes(d,pass);
    }

    private void clear(int y,int l,int r){
        for(int x=l;x<=r;x++)pixels.setRGB(x,y,0);
    }

    // One boundary per row of the original hand. The opening is transparent
    // so both skins, separate gloves and held objects can use the same top.
    private void hand(int y,int... bounds) {
        for(int k=0;k<bounds.length;k+=2)clear(y++,bounds[k],bounds[k+1]);
    }

    private void straightSleeves(boolean pass,boolean back) {
        boolean leftForward=!pass&&back;
        boolean rightForward=!pass&&!back;
        for(int y=42;y<=52;y++){
            clear(y,10,19); clear(y,44,53);
        }
        int l=leftForward?12:10, r=rightForward?43:45;
        panel("13578876531",41,11,20,46,l,l+9,48,l,l+9);
        panel("01356655421",41,43,52,46,r,r+8,48,r,r+8);
        stamp(l,45,".......431",".....54321","...5432110","2333222110","1345654321","..11233211",".......11");
        stamp(r,45,"134......","12344....","012344...","011122221","123444321","123321...","..10.....");
        if(!back){
            if(pass)clear(53,20,20);
            clear(53,43,43);
        }
        if(leftForward) {
            stamp(22,43,"34","456",".356","..345");
            hand(57,14,20,15,21,15,21);
        }
        if(rightForward){
            stamp(37,43,"...43","..544",".544","54");
            hand(58,42,48,42,48);
            stamp(36,55,".DB.BC",".BA..A","A");
        }
    }

    private void quarterSleeves(boolean pass,boolean reverse) {
        // The far cuff recedes. The near wrist crosses the waist and covers
        // part of the knot on the reverse sheet.
        for(int y=38;y<=60;y++){
            clear(y,12,21); clear(y,43,51);
        }
        panel("0123321",38,41,44,44,41,44,48,41,46);
        stamp(42,46,".121","01221","00121","01221","011");
        panel("135677765321",37,13,22,42,14,22,46,14,22,49,pass?15:16,24);
        stamp(15,42,".....54","....54","...54","..54");
        panel("345677666554321",55,23,42,60,23,42);
        panel("2356",55,reverse?36:27,reverse?39:30,60,reverse?37:28,reverse?40:31);
        belt(22,42);
        if(reverse)stamp(26,49,".BB.BBA","CEDBCDDB","CCBDEDBC","CBDCDBC",".ABBCBA",".CB.BD","BA..BD","A...AC",".....A");
        else stamp(39,49,".BBA","BDCBA","BCDE","BDCC","ABC",".DB",".CB",".BA",".A");
        stamp(pass?15:16,46,"......431","....54321","..5432110","233221110","134565431",".12333211",".....1111");
        if(pass)hand(53,18,23,18,25,18,26,19,25,19,25,19,26,20,26,20,26);
        else hand(53,18,23,19,26,20,28,21,27,22,29,23,29,23,29,24,28);
    }

    private void profileSleeve(boolean pass,boolean reverse) {
        for(int y=40;y<=60;y++)clear(y,21,44);
        panel("1234555544321",40,23,38,44,23,36,46,23,37,47,24,37,55,23,37,60,24,36);
        if(!reverse)stamp(32,41,"...443","..663",".663","663","63","3");
        if(pass)panel("12321",41,36,37,46,36,39,49,37,40);
        belt(23,37);
        if(reverse)stamp(34,49,".BBBA","ACDDE","BDCD",".CB","..BA","..CB");
        // At full reach the inside of the cuff rises. Let the hand cover
        // the last turn of the sash and the forward end of the waist seam.
        if(pass){
            panel("135787665421",39,22,32,44,23,33,49,26,36);
            stamp(25,43,"......43",".....43","....43","...43","..43",".43");
            stamp(26,47,"......24321","....4322211","..322222111","12345654321",".1123443211","....11111");
            hand(52,30,35,30,37,31,38,31,37,31,37,31,37,32,37,32,37,33,38);
        }else{
            panel("135787665421",39,22,32,43,24,34,47,27,37);
            stamp(26,41,"......43",".....43","....43","...43","..43");
            stamp(27,45,"......24321","....4322211","..322222111","12345654321",".1123443211","....112211");
            hand(51,31,37,32,39,33,40,34,40,34,39,35,41,35,41,36,42,37,41,38,40);
        }
    }

    private void rearSleeves(boolean pass,boolean reverse){
        for(int y=40;y<=57;y++){
            clear(y,14,19); clear(y,41,52);
        }
        panel("124554321",39,15,21,44,pass?17:15,21,48,pass?18:15,21);
        stamp(pass?18:15,46,".231","1221","13431",".111");
        panel("135677765321",39,39,48,44,40,49,49,pass?42:43,pass?50:52);
        stamp(40,40,".45",".456","..45","..456","...45","...456");
        stamp(pass?42:43,45,"134","12345","1123455","112223333","134565431","11333221",".11");
        for(int y=51;y<=56;y++)dot(41,y,'1');
        if(reverse) stamp(38,49,"..BBA",".BDDB","BDCCB",".BCB","..BA","..CB","..BA","..A");
        if(!pass){
            clear(56,17,21);
            // The far wrist slips behind the belt.
            stamp(19,46,"11","21","10","1B","1C");
        }
    }

    private void gaiters(int d,boolean pass){
        if(d==0 || d==4){
            if(pass){
                panel("npppppnnkk",78,20,29,88,20,29,90,21,28);
                panel("nppppnnnkk",78,34,43,88,34,43,90,35,42);
            } else {
                panel("nppppnnkk",78,21,30,84,21,30,85,22,29);
                panel("npppppnnkk",78,34,44,88,35,44,89,35,43);
            }
        }else if(d==1){
            if(pass){
                panel("nnnpppnnkk",78,32,42,87,32,42);
                panel("npppppnnkk",78,23,33,88,23,32,90,23,32);
            }else{
                panel("npppppnnkk",78,20,30,83,20,30,87,20,29,89,21,29);
                panel("nnnpppnnkk",78,35,44,86,35,44);
            }
        }else if(d==2){
            if(pass){
                panel("nnnppppppnnkk",78,25,36,88,25,36);
            }else{
                panel("nnnppnnkk",77,27,36,85,30,37,88,31,37);
                panel("npppppnnkk",77,25,35,83,21,30,87,19,27);
            }
        }else if(pass){
            panel("nppppnnnkk",78,21,30,87,21,30);
            panel("knnppppnnk",78,31,40,88,31,40);
        }else{
            panel("nnnkk",78,23,29,87,24,29);
            panel("knnppppnnkk",78,28,38,85,27,38,89,27,37);
        }
    }

    // Top corners, hem corners, and the heights at the two knees.
    // Let the outside pleats follow the shin. The overlap hangs between them.
    private static final int[][] PASS={
        {21,42,18,45,83,83}, {22,42,20,45,84,81}, {23,37,22,39,82,83},
        {20,41,18,43,81,84}, {21,42,18,45,83,83}
    };
    private static final int[][] REACH={
        {21,42,18,47,79,85}, {21,42,17,47,84,80}, {23,37,19,41,81,83},
        {20,41,20,42,81,84}, {21,42,18,47,79,85}
    };
    private static int blend(int a,int b,int t,int span) {
        return a+Math.round((b-a)*(float)t/span);
    }
    private void skirt(int d,boolean pass,boolean reverse){
        int[] cut=(pass?PASS:REACH)[d];
        int start=d==2?57:55;
        int bottom=Math.max(cut[4],cut[5])+1;
        for(int y=start;y<=bottom;y++) {
            int t=y-start, span=bottom-start;
            int l=blend(cut[0],cut[2],t,span), r=blend(cut[1],cut[3],t,span);
            if(d==2 && !pass) {
                // Draw a continuous fold over the bent knee before flaring out.
                l=y<=70?blend(23,25,t,13):blend(25,19,y-70,14);
                r=y<=68?37:blend(37,40,y-68,16);
            }
            if(d==1 && !pass)l=blend(21,17,t,span);
            int seamStart=d==0?28:d==1?(reverse?36:27):d==3?27:d==4?31:29;
            int seamEnd=d==0?(pass?29:31):d==1?(reverse?40:pass?29:25):
                    d==2?(pass?30:26):d==3?(pass?26:28):(pass?32:34);
            int seam=blend(seamStart,seamEnd,t,span);
            int light=blend((cut[0]+cut[1])/2,cut[4]>cut[5]?l+6:r-6,t,span);
            for(int x=l;x<=r;x++){
                int edge=blend(cut[4],cut[5],x-l,r-l);
                if(x-l<3||r-x<3)edge--;
                if(d<=1 && x==seam)edge++;
                if(y>edge)continue;
                int shade="1245677777666555443210".charAt((x-l)*22/(r-l+1))-'0';
                if(x-l>=2 && r-x>=2){
                    if(Math.abs(x-light)<=1 && t>=7)shade++;
                    if(d<2) {
                        if(x==seam)shade=1;
                        else if(x==seam+1)shade=3;
                        else if(x==seam-1)shade=4;
                    }else if(x==seam || x==seam-1)shade-=2;
                    int fold=seam>32?l+5+(span-t)/5:r-5-(span-t)/5;
                    if(t>4 && x>=fold && x<fold+2)shade-=2;
                    if(!pass && (d==0||d==4) && t>9 && x<seam)shade--;
                }
                if(y==edge)shade=1;
                else if(y==edge-1)shade=Math.min(3,shade);
                dot(x,y,(char)('0'+Math.max(0,Math.min(8,shade))));
            }
        }
    }

    private void shoes(int d,boolean pass){
        // Each stamp starts at the tabi and ends at the sole. Paint the
        // distant shoe first wherever the feet overlap in projection.
        if(d==0 || d==4){
            if(pass){
                stamp(19,88,"..npppppnnk","..uvwwwwvuk","...vwwwvuk","...vwwwvuk",
                    "..avwwwvak",".avwwwwvak",".awvwwabvk","avwwvabuvk","awwwabvvk",
                    "acccccbbk",".abbbbbk","..kkkkk");
                stamp(34,88,"nppppnnkk","nuvwwwvuk",".vwwwwuk",".uvwwwvu",
                    ".avwwwwak",".abvwwwwak",".bvawwvvak",".bavabvwwak","..bvvaavwak",
                    "..acccccbbk","...abbbbbk","....kkkkk");
                if(d==4){
                    stamp(19,92,"...uvwvvk",".avwwwwvak","abvwwwwvak","abvwwwwvak","acuvvvvbak","accccccbbk",".abbbbbbk","..kkkkkk");
                    stamp(35,92,".uvwwwvk","avwwwwvak","avwwwwvvak","avwwwwvvak","abvvvvvvbk","accccccbbk",".abbbbbbk","..kkkkkk");
                }
            }else{
                if(d==0){
                    stamp(22,84,"npppppnnk","nppppnnk",".vwwwwak",".vwwwvak","avwwwvak","avwwvabk",
                        "bvwvabuk","bvwabuvk","acccccbk","abbbbbbk",".kkkkkk","..kkkk");
                    stamp(35,88,"npppppnnkk","uvwwwwvuk",".vwwwwvuk",".uvwwwvak",".uvwwwvak","..avwwwk",
                        ".avabwwwak",".avvabwvvbk",".avwvabwwvak","..avwvabwwak","..acccccccbk","...abbbbbbbk","....kkkkkkk");
                }else{
                    // Heel tipped up. Show the underside, not front-facing toe straps.
                    stamp(20,84,".npppppnnkk",".npppppnnk","..vwwvvuk","..uvwwvak","..avwwvak",".accccccak","abbbbbbbak",
                        "abaaaaabbk","abbbbbbakk",".aabbbbakk","..kkaaaak",".....kkk");
                    stamp(35,88,"npppppnnkk","uvwwwwvuk",".vwwwwvuk",".vwwwwvuk","..vwwwvk",".avwwwvak",".avwwwwvk",
                        ".avwwwwvak",".abvwwvvak",".abvvvvvak","..acccccbk","...abbbbk","....kkkk");
                }
            }
        } else if(d==1){
            if(pass){
                stamp(32,87,"nnnpppnnkk","nuvvvvvuuk",".uvvvvvuuk","..vvvvuakk",".avvvvvaabkk",
                    ".avuuvvvabbck",".bvvvaavvabbk",".bvvvvabvvabk",".accccccccbbk",".abbbbbbbbbak","....kkkkkkkk");
                stamp(23,88,"npppppnnkk","uvwwwwvuk","vwwwwwvuk","avwwwvvuk",".vwwwwabk",
                    "avwwwwavaa","avwwwwbvaack","avvwwabwwabk","awwvabwwvvak","acccccccccbk",".abbbbbbbbbk","...kkkkkkkk");
            }else{
                stamp(36,86,"nppppnnkk","nppppnnkk",".uvvvvuk",".uvvvvak",".avvvvabbbk","..uvvvvabbck",
                    ".avvvvabvvabk",".bvvvabuvaabk",".accccccccbbk",".abbbbbbbbak",".kaaaaaaaak",".kkkkkkkk","..kkkk");
                stamp(20,89,".nppppnnkk",".uvwwwvvuk",".vwwwwvvk","avwwwwvvk","avwwwwvaabk",
                    "avwwwvabvvbk","bvwwvabwwvbk","acvvabwwwvak",".accccccccbk","....abbbbbbk",".......kkkk");
            }
        } else if(d==2){
            if(pass){
                // Sliver of the trailing heel behind the planted instep.
                stamp(25,88,".npppppnnnkk",".uvwwwwvvuk",".avwwwwvvvuk","..vwwwwwwvuk",".avwwwwvvaabk",
                    ".avwwwwwwvabbck",".avwwwwvabvvabck",".buvwwwabvvvvaak",".accccccccccccbk",
                    "..abbbbbbbbbbbbk","....kkaaaaaaaakk",".....kkkkkkkkkk");
            }else{
                stamp(31,88,"npppnnk","uvvvvuak","avvvvvaabbk",".avvvvvabbck",".bvvvvabvvabk",
                    "..bvvabvvvvbk",".accccccccbbk",".abbbbbbbbbbk",".kaaaaaaaaak",".kkkkkkkkkkk",".kkkkkkkk","..kkkk");
                stamp(19,86,".npppppnnk","nppppnnkk","uvwwvvuk",".vwwwvk","avwwvvk","bwwwvvaak",
                    "bvwwwwabck","acvwwwwabbk","kacvwwabvbk",".kabvabvvvbk",".kkaccccccbk","..kkabbbbbbk","....kkkkkkk");
            }
        } else if(pass){
            stamp(21,87,"npppppnnkk","uvwwwwvvuk","avwwwvvvak",".avwwwvvak",".avwwwwvak",
                "abvwwwwvakk","abvwwwwvabk","abvvvvvvabk","acccccccbbk","abbbbbbbbak","kkkkkkkkk",".kkkk");
            stamp(30,88,".nppppnnnkk",".uvwwwwvvuk",".avwwwwvvk",".avwwwwvvak",".avwwwwvvaak",
                ".avwwwwvvabck",".abwwwvvvaabk",".acvvvvvvaabk",".accccccccbbk",".abbbbbbbbbk",".kkkkkkkkk","..kkkk");
        } else {
            stamp(24,87,".nnnkkkkk",".npppnkkk",".uvvvvukk",".uvvvvakk","..avvvvkk",".avvvvbkk",
                ".bvvvvbak",".bcvvvbbk","abcccccbk","abbbbbbbk","kaaaaaakk",".kkkkkkk","..kkk");
            stamp(28,88,"knpppppnnk","knpppppnnk","kuwwwwvvuk","kuwwwwvvuk","kavwwwvvuk",
                "kavwwwvvaakk","kavwwwwvvabck","kavwwwwvvabbk","kabvvvvvvabbk","kaccccccccbbk",
                "kabbbbbbbbbbk","....kaaaaaaak","........kkkk");
        }
    }
}
