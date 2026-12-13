/**
 * Models of children, as if of shiny clay, for the pages here that draw a game's pictures: each a distance field in GLSL, with how far any
 * point is from it in `map`, and the color and gloss of what is there in `paint`.
 */
// What a model is measured with, and the uniforms that tell one from the next
const HEAD = `#version 300 es
precision highp float;
uniform vec2 size; uniform float span; uniform vec2 mid; uniform vec2 turn; // yaw, pitch
uniform vec3 c1, c2, c3; uniform ivec4 k; uniform vec4 f;
out vec4 color;
float ell(vec3 p, vec3 r){ float a=length(p/r), b=length(p/(r*r)); return a*(a-1.)/b; }
float cap(vec3 p, vec3 a, vec3 b, float r, float s){ vec3 d=b-a; float t=clamp(dot(p-a,d)/dot(d,d),0.,1.); return length(p-a-d*t)-mix(r,s,t); }
float box(vec3 p, vec3 b, float r){ vec3 q=abs(p)-b+r; return length(max(q,0.))+min(max(q.x,max(q.y,q.z)),0.)-r; }
float cyl(vec3 p, float r, float h, float e){ vec2 d=vec2(length(p.xz)-r+e, abs(p.y)-h+e); return length(max(d,0.))+min(max(d.x,d.y),0.)-e; }
float cone(vec3 p, float r0, float r1, float h, float e){ float t=clamp((p.y+h)/(2.*h),0.,1.); vec2 d=vec2((length(p.xz)-mix(r0,r1,t)+e)*.9, abs(p.y)-h+e); return length(max(d,0.))+min(max(d.x,d.y),0.)-e; }
float slab(float d, float z, float h, float e){ vec2 w=vec2(d+e, abs(z)-h+e); return length(max(w,0.))+min(max(w.x,w.y),0.)-e; }
float sm(float a, float b, float s){ float h=max(s-abs(a-b),0.)/s; return min(a,b)-h*h*s*.25; }
float smx(float a, float b, float s){ return -sm(-a,-b,s); }
vec2 U(vec2 a, vec2 b){ return a.x<b.x?a:b; }
vec2 rot(vec2 p, float a){ float s=sin(a), c=cos(a); return vec2(c*p.x-s*p.y, s*p.x+c*p.y); }
float hash(vec3 p){ return fract(sin(dot(p,vec3(12.9,78.2,37.7)))*43758.5); }
float noise(vec3 p){ vec3 i=floor(p), g=fract(p); g=g*g*(3.-2.*g); float r=0.; for(int n=0;n<8;n++){ vec3 o=vec3(n&1,(n>>1)&1,(n>>2)&1); vec3 w=mix(1.-g,g,o); r+=w.x*w.y*w.z*hash(i+o);} return r; }
float star(vec2 p, float r){ float a=atan(p.x,p.y), n=6.2832/5.; a=mod(a+n*.5,n)-n*.5; p=length(p)*vec2(cos(a),abs(sin(a))); vec2 t=vec2(r,0.), i=r*.5*vec2(cos(n*.5),sin(n*.5)); vec2 e=i-t, w=p-t; vec2 b=w-e*clamp(dot(w,e)/dot(e,e),0.,1.); return length(b)*sign(e.x*w.y-e.y*w.x)*-1.; }
`;
// Seen from straight ahead and lit from the upper left, with soft shadows and a clear background
const TAIL = `
vec3 norm(vec3 p){ vec2 e=vec2(.002,0.); return normalize(vec3(map(p+e.xyy).x-map(p-e.xyy).x, map(p+e.yxy).x-map(p-e.yxy).x, map(p+e.yyx).x-map(p-e.yyx).x)); }
void main(){
  vec4 sum=vec4(0.);
  for(int s=0;s<9;s++){
    vec2 uv=(gl_FragCoord.xy+vec2(s%3,s/3)/3.-size*.5+.16)/size.y*span;
    vec3 o=vec3(uv,12.), d=vec3(0.,0.,-1.);
    o.yz=rot(o.yz,-turn.y); d.yz=rot(d.yz,-turn.y); o.xz=rot(o.xz,turn.x); d.xz=rot(d.xz,turn.x); o.xy+=mid;
    float t=0.; vec2 h; bool hit=false;
    for(int i=0;i<170;i++){ h=map(o+d*t); if(h.x<.0012){hit=true;break;} t+=h.x*.75; if(t>24.) break; }
    if(!hit) continue;
    vec3 p=o+d*t, n=norm(p);
    vec4 m=paint(h.y,p,n); vec3 base=m.rgb*m.rgb; float g=m.a;
    vec3 L=normalize(vec3(-.55,.75,.65)); L.xz=rot(L.xz,turn.x);
    float sh=1., st=.04; for(int i=0;i<22;i++){ float q=map(p+n*.01+L*st).x; sh=min(sh,9.*q/st); st+=clamp(q,.03,.3); if(sh<.02||st>4.) break; } sh=clamp(sh,0.,1.);
    float ao=0., w=1.; for(int i=1;i<6;i++){ float q=float(i)*.09; ao+=w*(q-map(p+n*q).x); w*=.6; } ao=clamp(1.-1.5*ao,.25,1.);
    float nl=dot(n,L), dif=mix(max(nl,0.),max(nl*.5+.5,0.)*max(nl*.5+.5,0.),.45);
    vec3 H=normalize(L-d);
    float sp=pow(max(dot(n,H),0.),mix(12.,140.,g))*mix(.06,.9,g)*sh, fr=pow(1.-max(dot(n,-d),0.),3.);
    vec3 c=base*(dif*mix(.4,1.,sh)*vec3(1.22,1.14,1.0)+ao*mix(vec3(.2,.17,.16),vec3(.40,.45,.54),n.y*.5+.5));
    c+=base*base*.1+sp+fr*ao*mix(.04,.26,g)*vec3(.9,.95,1.);
    sum+=vec4(sqrt(clamp(c,0.,1.)),1.);
  }
  color=sum/9.;
}`;
/**
 * A child, with the number of its hair, mood, pose and what it holds in `k`, the colors of its skin, hair and shirt, which its stand has too, in `c`, and in `f` whether
 * it has a bandage, a stand, stripes and jeans.
 */
const KID = `
const vec3 HC=vec3(0.,2.78,0.);
vec3 pa(){ return k.w==19?vec3(0.,.34,-.02): k.w==17?vec3(-1.12,.62,.4): k.z==2?vec3(0.,1.3,1.02): k.z==1||k.z==3?vec3(-1.5,3.0,.35):vec3(-1.42,.62,.35); }
vec2 prop(vec3 p){
  int q=k.w; vec2 r=vec2(1e3,0.);
  if(q==1||q==2){ r=vec2(cone(p-vec3(0,-.25,0),.3,.42,.3,.05),20.); r=U(r,vec2(cyl(p-vec3(0,.04,0),.47,.08,.04),20.)); float top=q==1?.55:1.15; r=U(r,vec2(cap(p,vec3(0,0,0),vec3(0,top,0),.05,.05),21.)); vec3 l=p-vec3(.2,.55,0); l.xy=rot(l.xy,-.6); r=U(r,vec2(ell(l,vec3(.28,.12,.1)),21.)); l=p-vec3(-.2,q==1?.6:.7,0); l.xy=rot(l.xy,.6); r=U(r,vec2(ell(l,vec3(.28,.12,.1)),21.));
    if(q==2){ vec3 w=p-vec3(0,1.3,.05); float a=atan(w.y,w.x); float s=1.2566; a=mod(a+s*.5,s)-s*.5; float l2=length(w.xy); r=U(r,vec2(ell(vec3(l2*cos(a)-.34,l2*sin(a),w.z),vec3(.27,.2,.1)),22.)); r=U(r,vec2(ell(w-vec3(0,0,.06),vec3(.19,.19,.13)),23.)); } }
  if(q==3){ vec3 b=p; b.yz=rot(b.yz,.5); b.x=abs(b.x); b.xz=rot(b.xz,-.3); r=vec2(box(b-vec3(.42,0,0),vec3(.42,.5,.05),.03),24.); r=U(r,vec2(box(b-vec3(.39,0,-.06),vec3(.37,.45,.05),.03),25.)); }
  if(q==4){ r=vec2(slab(star(p.xy,.62),p.z,.14,.09),23.); }
  if(q==5){ r=vec2(length(p)-.46,26.); }
  if(q==6){ r=vec2(cone(p-vec3(0,.22,0),.16,.42,.3,.04),23.); vec3 h=p-vec3(0,.28,0); h.x=abs(h.x)-.42; r=U(r,vec2(length(vec2(length(h.xy)-.16,h.z))-.05,23.)); r=U(r,vec2(cyl(p-vec3(0,-.2,0),.08,.2,.02),23.)); r=U(r,vec2(box(p-vec3(0,-.45,0),vec3(.28,.12,.28),.03),27.)); }
  if(q==7){ r=vec2(box(p,vec3(.46,.4,.4),.05),28.); r=U(r,vec2(box(p-vec3(0,.36,0),vec3(.5,.1,.44),.04),28.)); vec3 b=p-vec3(0,.56,0); b.x=abs(b.x)-.17; b.xy=rot(b.xy,-.5); r=U(r,vec2(length(vec2(length(b.xy*vec2(1.,1.4))-.14,b.z))-.05,29.)); }
  if(q==8){ r=vec2(cyl(p-vec3(0,-.15,0),.56,.24,.06),30.); r=U(r,vec2(cyl(p-vec3(0,.2,0),.38,.18,.06),31.)); for(int i=0;i<3;i++){ float x=float(i-1)*.2; r=U(r,vec2(cyl(p-vec3(x,.48,.05),.035,.13,.01),29.)); r=U(r,vec2(ell(p-vec3(x,.68,.05),vec3(.045,.08,.045)),32.)); } }
  if(q==9){ r=vec2(ell(p-vec3(0,.75,0),vec3(.52,.62,.52)),29.); r=U(r,vec2(cap(p,vec3(0,.1,0),vec3(.12,-.6,0),.018,.018),25.)); }
  if(q==10){ r=vec2(cone(p-vec3(0,-.2,0),.05,.27,.4,.03),33.); r=U(r,vec2(length(p-vec3(0,.36,0))-.33,31.)); r=U(r,vec2(length(p-vec3(0,.72,0))-.11,29.)); }
  if(q==11){ r=vec2(cyl(p,.42,.42,.12),34.); r=U(r,vec2(cyl(p-vec3(0,.5,0),.36,.07,.04),29.)); r=U(r,vec2(length(p-vec3(0,.6,0))-.09,29.)); }
  if(q==12){ vec3 v=p-vec3(0,-.2,0); float s=max(abs(length(v/vec3(1.,1.1,1.))-.42)-.04, v.y-.1-.12*sin(atan(v.z,v.x)*5.)); r=vec2(s*.6,35.); vec3 w=p-vec3(.45,-.5,.3); w.xy=rot(w.xy,.8); r=U(r,vec2(box(w,vec3(.2,.16,.04),.03),35.)); w=p-vec3(-.5,-.52,.25); w.xy=rot(w.xy,-.5); r=U(r,vec2(box(w,vec3(.15,.12,.04),.03),35.)); }
  if(q==13){ vec3 u=p-vec3(0,.55,0); float a=atan(u.z,u.x); float d=max(abs(length(u*vec3(1.,1.25,1.))-.85)-.03,-u.y+.04*cos(a*8.)); r=vec2(d*.7,36.); r=U(r,vec2(cap(p,vec3(0,1.2,0),vec3(0,-.55,0),.035,.035),27.)); }
  if(q==14){ r=vec2(cone(p-vec3(0,-.1,0),.34,.42,.36,.04),25.); r=U(r,vec2(cyl(p-vec3(0,.28,0),.40,.04,.03),29.)); vec3 s=p-vec3(.28,-.05,.34); r=U(r,vec2(sm(ell(s,vec3(.14,.3,.06)),ell(s-vec3(.1,-.2,0.),vec3(.1,.3,.06)),.1),29.)); vec3 b=p; b.xy=rot(b.xy,.35); r=U(r,vec2(cap(b,vec3(0,.2,0),vec3(0,.95,0),.05,.05),27.)); }
  if(q==15){ r=vec2(sm(length(p-vec3(-.13,0,0))-.36,length(p-vec3(.13,0,0))-.36,.12),29.); r=U(r,vec2(cap(p,vec3(0,.3,0),vec3(.06,.55,0),.035,.03),27.)); vec3 l=p-vec3(.22,.5,0); l.xy=rot(l.xy,-.4); r=U(r,vec2(ell(l,vec3(.17,.08,.05)),21.)); }
  if(q==16){ float a=atan(p.y,p.x); r=vec2(slab(length(p.xy)-.46-.04*cos(a*12.),p.z,.07,.04),37.); r=U(r,vec2(slab(length(p.xy)-.27,p.z-.07,.05,.03),25.)); vec3 b=p-vec3(0,-.62,-.03); b.x=abs(b.x)-.14; b.xy=rot(b.xy,.2); r=U(r,vec2(box(b,vec3(.1,.34,.03),.02),37.)); }
  if(q==17){ r=vec2(cap(p,vec3(0,1.7,0),vec3(0,-.2,0),.05,.05),27.); r=U(r,vec2(cone(vec3(p.x,p.y+.38,p.z*1.5),.4,.14,.24,.04)+.02*sin(p.x*40.),38.)); }
  if(q==18){ r=vec2(box(p-vec3(0,-.1,0),vec3(.42,.2,.28),.04),36.); float s=ell(p-vec3(0,.25,0),vec3(.24,.28,.12))+.03*sin(p.x*18.+p.y*9.); r=U(r,vec2(s*.7,25.)); }
  if(q==19){ vec3 b=p-vec3(0,-.38,.1); b.y-=.25*smoothstep(.5,.95,abs(b.x)); r=vec2(box(b,vec3(.95,.05,.25),.045),37.); b=p-vec3(0,-.52,.1); b.x=abs(b.x)-.55; b.z=abs(b.z)-.18; r=U(r,vec2(length(b)-.11,29.)); }
  if(q==20){ r=vec2(cyl(p.xzy,.36,.09,.06),33.); }
  return r;
}
vec2 map(vec3 p){
  vec3 h=p-HC; vec2 r;
  float head=sm(ell(h,vec3(1.05,1.,.98)), ell(h-vec3(0.,-.28,.12),vec3(.92,.72,.85)),.2);
  vec3 a=vec3(abs(h.x),h.yz); head=sm(head,ell(a-vec3(1.04,-.1,0.),vec3(.2,.25,.13)),.06);
  head=sm(head,length(h-vec3(0.,-.16,1.0))-.1,.08);
  r=vec2(head,1.);
  // hair
  float hair=ell(h-vec3(0.,.14,-.1),vec3(1.15,1.05,1.1));
  float face=ell(h-vec3(k.x==0?.12:0.,-.42,.95),vec3(.98,k.x==3?.92:1.0,.95));
  if(k.x==3) hair-=.09*(sin(h.x*9.)*sin(h.y*9.)*sin(h.z*9.))+.06;
  hair=smx(hair,-face,.08);
  if(k.x==1){ hair=min(hair,ell(a-vec3(1.2,.15,-.25),vec3(.42,.5,.4))); r=U(r,vec2(length(a-vec3(.98,.3,-.2))-.16,3.)); }
  if(k.x==2){ vec3 t=h-vec3(.95,.2,-.75); t.xy=rot(t.xy,.5); hair=sm(hair,ell(t,vec3(.36,.85,.36)),.1); }
  if(k.x==4){ hair=sm(hair,smx(ell(h-vec3(0.,-.5,-.35),vec3(1.2,1.25,.75)),-(h.y+1.35),.1),.1); }
  if(k.x==5){ hair=min(hair,length(h-vec3(0.,1.25,-.15))-.42); r=U(r,vec2(length(vec2(length(h.xz+vec2(0.,.12))-.3,h.y-.95))-.08,3.)); }
  if(k.x==0){ hair=sm(hair,ell(h-vec3(.25,1.1,.25),vec3(.42,.2,.3)),.15); }
  r=U(r,vec2(hair,2.));
  if(f.x>.5){ vec3 b=h; b.xy=rot(b.xy,.25); float w=max(ell(h,vec3(1.2,1.12,1.18)),abs(b.y-.42)-.2); r=U(r,vec2(w,9.)); }
  // body
  vec3 s=vec3(abs(p.x),p.yz);
  float body=cone(p-vec3(0.,1.3,0.),.64,.42,.55,.2); r=U(r,vec2(body,3.));
  r=U(r,vec2(sm(cone(p-vec3(0.,.82,0.),.63,.62,.16,.1),cap(s,vec3(.3,.75,0.),vec3(.33,.45,0.),.3,.28),.1),4.));
  r=U(r,vec2(cap(s,vec3(.33,.5,0.),vec3(.33,.2,0.),.17,.15),1.));
  r=U(r,vec2(max(ell(s-vec3(.36,.08,.12),vec3(.26,.2,.38)),-s.y-.02),5.));
  vec3 A=vec3(.5,1.62,0.), E, H; bool R=p.x>0.;
  int z=k.z;
  if(z==1){E=vec3(1.0,1.75,.1);H=vec3(1.38,2.45,.2);} else if(z==2){E=vec3(.85,1.2,.3);H=vec3(.42,1.2,.85);} else if(z==3&&!R){E=vec3(1.0,1.75,.1);H=vec3(1.4,2.45,.25);} else if(z==4){E=vec3(.88,1.2,.25);H=vec3(.25,1.05,.72);} else if(z==5){E=vec3(1.0,1.5,.4);H=vec3(.82,2.2,.82);} else {E=vec3(.8,1.3,.05);H=vec3(.92,.92,.2);}
  r=U(r,vec2(sm(cap(s,A,mix(A,E,.75),.21,.22),body,.08),3.));
  r=U(r,vec2(sm(sm(cap(s,A,E,.14,.13),cap(s,E,H,.13,.11),.03),length(s-H)-.18,.06),1.));
  if(f.y>.5) r=U(r,vec2(cyl(p-vec3(0.,-.12,0.),1.25,.12,.05),6.));
  if(k.w>0) r=U(r,prop(p-pa()));
  return r;
}
vec4 paint(float m, vec3 p, vec3 n){
  if(m<1.5){ vec3 h=p-HC; vec3 c=c1; if(h.y>-1.05&&h.z>.3&&abs(h.x)<.95&&length(h)<1.4){
      vec2 q=h.xy; vec2 e=vec2(abs(q.x),q.y); bool sad=k.y==2;
      c=mix(c,vec3(.95,.45,.42),.38*smoothstep(.24,.05,length((e-vec2(.6,-.34))*vec2(1.,1.2))));
      float ed=length((e-vec2(.36,-.02))/vec2(.125,.185)); if(ed<1.) c=vec3(.13,.08,.08); if(length(q-vec2(.36*sign(q.x)-.035,.06))<.05) c=vec3(1.);
      vec2 b=e-vec2(.37,.34+(sad?0.:.04)); b=rot(b,sad?.45:-.12); if(abs(b.x)<.16&&abs(b.y+b.x*b.x*1.6)<.032) c=c2*.6;
      if(k.y==0){ vec2 w=q-vec2(0.,-.3); if(abs(length(w)-.25)<.032&&w.y<-.1) c=vec3(.42,.12,.12); }
      if(k.y==1){ vec2 w=q-vec2(0.,-.38); if(length(w*vec2(1.,.95))<.27&&w.y<0.) c=w.y>-.07?vec3(1.):length(w-vec2(0.,-.28))<.13?vec3(.9,.42,.42):vec3(.45,.1,.12); }
      if(k.y==2){ vec2 w=q-vec2(0.,-.78); if(abs(length(w)-.24)<.032&&w.y>.13) c=vec3(.42,.12,.12); }
      if(k.y==3){ if(length((q-vec2(0.,-.5))/vec2(.1,.13))<1.) c=vec3(.42,.1,.12); }
    } return vec4(c,.12); }
  if(m<2.5) return vec4(c2*(1.+.12*sin(p.x*26.+sin(p.y*7.)*2.)),.3);
  if(m<3.5){ vec3 c=c3; if(f.z>.5&&fract(p.y*2.6)<.42) c=mix(c3,vec3(1.),.82); return vec4(c,.05); }
  if(m<4.5) return vec4(f.w>.5?vec3(.28,.38,.62):vec3(.36,.30,.30),.05);
  if(m<5.5) return vec4(p.y<.02?vec3(.95):vec3(.86,.3,.26),.35);
  if(m<6.5) return vec4(c3,.5);
  if(m<9.5) return vec4(.97,.95,.9,.05);
  vec3 q=p-pa();
  if(m<20.5) return vec4(.82,.45,.28,.2);
  if(m<21.5) return vec4(.36,.68,.28,.3);
  if(m<22.5) return vec4(.96,.42,.62,.3);
  if(m<23.5) return vec4(.99,.79,.2,.85);
  if(m<24.5) return vec4(.2,.5,.82,.3);
  if(m<25.5) return vec4(.98,.97,.94,.15);
  if(m<26.5){ vec3 d=normalize(q); float a=0.; vec3 v[6]=vec3[6](vec3(.2,.25,.95),vec3(.95,.3,.1),vec3(-.75,.5,.4),vec3(-.5,-.75,.42),vec3(.55,-.75,.35),vec3(.1,.95,.2)); for(int i=0;i<6;i++) a=max(a,dot(d,normalize(v[i]))); return vec4(a>.93?vec3(.12):vec3(.97),.5); }
  if(m<27.5) return vec4(.68,.45,.25,.2);
  if(m<28.5) return vec4(abs(q.x)<.09||abs(q.z)<.09?vec3(.99,.8,.25):vec3(.48,.36,.8),.3);
  if(m<29.5) return vec4(.9,.22,.22,.8);
  if(m<30.5) return vec4(q.y>-.02-.09*abs(sin(atan(q.z,q.x)*5.))?vec3(.99,.95,.9):vec3(.75,.5,.3),.2);
  if(m<31.5) return vec4(.98,.66,.74,.35);
  if(m<32.5) return vec4(1.,.75,.25,.2);
  if(m<33.5) return vec4(noise(q*14.)>.66?vec3(.4,.22,.13):vec3(.85,.62,.35),.1);
  if(m<34.5) return vec4(q.y<.1&&noise(q*8.)>.35?vec3(.8,.55,.3):vec3(.82,.92,.94),.9);
  if(m<35.5) return vec4(abs(q.y+.12)<.06?vec3(.98):vec3(.3,.6,.78),.7);
  if(m<36.5) return vec4(fract(atan(q.z,q.x)*8./6.2832)<.5&&k.w==13?vec3(.98,.85,.3):vec3(.25,.62,.68),.4);
  if(m<37.5) return vec4(.2,.45,.85,.4);
  return vec4(.93,.78,.4,.05);
}`;

/** What a picture of a model is made with, unless it says otherwise. */
const PLAIN = { w: 200, h: 200, span: 4, mid: [0, 0], turn: [.25, .2], c: [], k: [0, 0, 0, 0], f: [0, 0, 0, 0] };

const clay = document.createElement('canvas');
const gl = clay.getContext('webgl2', { preserveDrawingBuffer: true });
const programs = new Map();

function program(model) {
    if (programs.has(model)) return programs.get(model);

    const made = gl.createProgram();
    for (const [type, source] of [[gl.VERTEX_SHADER, '#version 300 es\nin vec2 a; void main() { gl_Position = vec4(a, 0, 1); }'], [gl.FRAGMENT_SHADER, HEAD + model + TAIL]]) {
        const shader = gl.createShader(type);
        gl.shaderSource(shader, source);
        gl.compileShader(shader);
        if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(shader));
        gl.attachShader(made, shader);
    }
    gl.linkProgram(made);
    programs.set(model, made);

    return made;
}

gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
gl.enableVertexAttribArray(0);

const rgb = (hex) => [1, 3, 5].map((at) => parseInt(hex.slice(at, at + 2), 16) / 255);

/** A picture of `model`, so many pixels wide and high and `span` units of the model high about its `mid`, seen from `turn` radians to the side and above. */
function shape(model, options) {
    const { w, h, span, mid, turn, c, k, f } = { ...PLAIN, ...options };
    const used = program(model);
    const at = (name) => gl.getUniformLocation(used, name);

    clay.width = w;
    clay.height = h;
    gl.viewport(0, 0, w, h);
    gl.useProgram(used);
    gl.vertexAttribPointer(gl.getAttribLocation(used, 'a'), 2, gl.FLOAT, false, 0, 0);
    gl.uniform2f(at('size'), w, h);
    gl.uniform1f(at('span'), span);
    gl.uniform2fv(at('mid'), mid);
    gl.uniform2fv(at('turn'), turn);
    ['c1', 'c2', 'c3'].forEach((name, index) => gl.uniform3fv(at(name), rgb(c[index] ?? '#ffffff')));
    gl.uniform4iv(at('k'), k);
    gl.uniform4fv(at('f'), f);
    gl.clear(gl.COLOR_BUFFER_BIT);
    gl.drawArrays(gl.TRIANGLES, 0, 3);

    const picture = document.createElement('canvas');
    picture.width = w;
    picture.height = h;
    picture.getContext('2d').drawImage(clay, 0, 0);

    return picture;
}

const SKINS = ['#f7cfae', '#c98d5f', '#8a5a3b', '#f2bd92', '#5f3c28', '#e3ab7c'];
const HAIRS = ['#3a2417', '#1d1615', '#1d1615', '#e0ad4a', '#2a1a14', '#3a2417'];
const SHIRTS = ['#f2b632', '#7a57c2', '#2fa36b', '#ee7fa5', '#e8553f', '#2f8fd0'];

/** One of six children, drawn as KID has it. */
const child = (who, options) => shape(KID, { w: 300, h: 330, span: 5.3, mid: [-.15, 2.05], turn: [.18, .12], c: [SKINS[who], HAIRS[who], SHIRTS[who]], ...options });
