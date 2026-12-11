// Regenerate the two-band frame atlases with Node.js and sharp.
const fs = require('node:fs/promises');
const path = require('node:path');
const sharp = require('sharp');
const destination = path.resolve(__dirname, '../app/src/main/res/drawable-nodpi');

const line = (d, width = 1, color = 'url(#metal)') =>
  `<path d="${d}" fill="none" stroke="${color}" stroke-width="${width}" stroke-linejoin="round" stroke-linecap="round"/>`;
const face = (d, fill = 'url(#enamel)', outline = 'url(#metal)', width = 1.2) =>
  `<path d="${d}" fill="${fill}" stroke="${outline}" stroke-width="${width}" stroke-linejoin="round"/>`;
const group = (transform, elements) => `<g transform="${transform}">${elements}</g>`;
const circle = (x,y,r,fill) => `<circle cx="${x}" cy="${y}" r="${r}" fill="${fill}"/>`;
function cabochon(x,y,r) {
  return circle(x,y,r+1.7,'url(#metal)') + circle(x,y,r,'url(#stone)') +
    circle(x-r*.25,y-r*.32,r*.18,'#ffffffbf');
}
function leaf(x,y,angle,length,width) {
  const blade = face(`M0 0 Q${-width} ${-length*.56} 0 ${-length} Q${width} ${-length*.46} 0 0Z`) +
    line(`M0 -1 Q-1 ${-length*.40} 0 ${-length*.86}`, .7);
  return group(`translate(${x} ${y}) rotate(${angle})`,blade);
}
function flower(x,y,n,length,width) {
  return Array.from({length:n},(_,i)=>leaf(x,y,i*360/n,length,width)).join('') + cabochon(x,y,length*.22);
}
function sprig(grain) {
  let ornament = line('M25 107 Q30 50 96 16',3);
  for (let i=0; i<6; i++) {
    const t=i/6, s=1-t;
    const x=s*s*25+2*s*t*30+t*t*96, y=s*s*107+2*s*t*50+t*t*16;
    const a=grain ? 15 : -18;
    ornament+=leaf(x,y,a+t*16,grain?19:24,grain?7:9);
    ornament+=leaf(x,y,grain?69:96,grain?19:21,grain?7:8);
  }
  return ornament;
}
function compass() {
  let motif = circle(54,72,29,'url(#metal)') + circle(54,72,26,'url(#enamel)');
  for(let i=0;i<32;i++) motif+=group(`rotate(${i*11.25} 54 72)`,line(`M54 48v${i%4===0?5:2}`,1.1));
  for(let i=0;i<8;i++) {
    const length=i%2===0 ? 22 : 13;
    motif+=group(`rotate(${i*45} 54 72)`,face(`M54 72l-4 -4L54 ${72-length}l4 ${length-4}Z`,'url(#metal)','none')+
      face(`M54 72V${72-length}l4 ${length-4}Z`,'#546475','none'));
  }
  return motif+cabochon(54,72,4);
}
function fan() {
  let motif=face('M23 88 Q26 47 63 28 Q84 33 94 46 L37 104 Q27 104 23 88Z');
  for (const [x,y] of [[27,64],[33,51],[42,41],[52,33],[63,28],[74,32],[85,37],[94,46]])
    motif+=line(`M35 99L${x} ${y}`,1.3);
  return motif+cabochon(35,99,4.4);
}
function fretDisk() {
  let motif=circle(53,73,26,'url(#metal)')+circle(53,73,23,'url(#stone)');
  const spiral='M48 51h14v6h-9v6h5v-3';
  for(let i=0;i<4;i++) motif+=group(`rotate(${90*i} 53 73)`,line(spiral,1.6));
  return motif+circle(53,73,8.1,'url(#metal)')+circle(53,73,5.8,'#133C35');
}

// Each cap starts on the upper rail and ends on the lower rail. Its decorations stay
// inside the fixed end section of the nine-slice. The app lays the two long rails between them.
const frames = [
  {id:'iris', metal:['#324956','#E2FBF5','#86BECA','#F7E8CE'], jewel:['#ABD7FA','#5D5FB1','#273956'],
    cap:'M110 12 C80 12 77 21 63 22 C42 20 44 39 33 45 C16 50 13 61 11 72 C16 101 39 99 48 115 Q55 132 110 132',
    ornament:()=>leaf(49,81,-45,31,11)+leaf(49,81,1,47,15)+leaf(49,81,56,37,13)+leaf(49,81,139,26,10)+leaf(49,81,215,22,8)+cabochon(49,81,5),rail:'petal'},
  {id:'laurel',metal:['#735132','#F7DA95','#AB8246','#FFF1C7'],jewel:['#D5D99C','#889762','#425A4B'],
    cap:'M110 12 Q50 11 29 42 Q10 65 18 92 Q34 131 110 132',ornament:()=>sprig(false),rail:'beads'},
  {id:'shell_bloom',metal:['#806770','#F9E6D6','#AB9493','#F9EFD9'],jewel:['#E3EFF0','#8FBFBD','#967FAD'],
    cap:'M110 12 Q88 13 79 23 Q53 10 44 34 Q17 30 20 55 Q0 72 19 92 Q18 114 45 112 Q56 136 79 121 Q96 133 110 132',
    ornament:()=>flower(52,72,5,30,16)+leaf(67,94,115,19,6)+leaf(67,48,53,22,7),rail:'petal'},
  {id:'gilt_fan',metal:['#783E25','#FFDF93','#BF8646','#FFF2BE'],jewel:['#DD8E66','#AB4441','#572638'],
    cap:'M110 12 L76 12 L71 17 Q30 20 16 62 L10 85 Q11 110 40 117 L58 126 L110 132',ornament:fan,rail:'fret'},
  {id:'swift',metal:['#476077','#FAFCFF','#8AB9C6','#F4F3EA'],jewel:['#E0F6FC','#658BA6','#3F6586'],
    cap:'M110 12 C66 10 30 31 12 66 C7 77 27 74 24 88 C25 119 76 132 110 132',
    ornament:()=>face('M19 77Q38 67 51 66Q52 43 89 27Q73 55 64 67L87 62L76 73Q61 81 48 79L29 96L35 80Z','url(#metal)')+
      line('M22 104Q53 92 88 95M37 111Q62 102 96 104',1.4),rail:'wave'},
  {id:'mariner',metal:['#896849','#EBD8AC','#8A9CAA','#FFEDC8'],jewel:['#5CA8BB','#284E66','#152E47'],
    cap:'M110 12 H76 L64 22 L44 22 L17 49 L17 59 L9 66 V78 L17 86 V95 L44 122 H65 L76 132 H110',ornament:compass,rail:'scale'},
  {id:'wheat',metal:['#86532C','#FFE4A3','#CA984E','#FFF2C1'],jewel:['#FFDD92','#CD994E','#866731'],
    cap:'M110 12 Q97 11 84 16 C44 21 24 51 17 86 Q14 110 36 121 Q56 132 110 132',ornament:()=>sprig(true)+line('M29 101Q41 73 81 51M31 105Q47 81 84 69',1.1),rail:'beads'},
  {id:'truss',metal:['#283945','#DDE8EC','#66899B','#B4C4D3'],jewel:['#C5F5FA','#538499','#263545'],
    cap:'M110 12 H59 L40 24 H28 L12 45 V99 L28 120 H40 L59 132 H110',
    ornament:()=>face('M20 52L59 22H85L38 65H20ZM20 92H38L85 122H56Z','url(#metal)')+
      line('M20 68H75M20 77H65',2)+cabochon(28,72,4)+cabochon(61,32,2.4)+cabochon(61,113,2.4),rail:'scale'},
  {id:'rosette',metal:['#875870','#FFE4D4','#C68DA7','#FFF0E2'],jewel:['#F7B5BD','#B4668B','#753B64'],
    cap:'M110 12 C76 10 84 26 53 24 C29 21 32 54 13 63 Q6 74 21 82 C34 95 23 115 46 119 Q73 134 110 132',
    ornament:()=>face('M20 73Q31 34 87 34Q73 62 39 76Q70 69 87 106Q50 108 22 79Z')+
      line('M28 73Q53 43 79 38M35 80Q66 91 78 100',1.2)+cabochon(34,75,6),rail:'wave'},
  {id:'jade_bi',metal:['#6D623B','#F0DCA0','#9B986B','#FFEFC4'],jewel:['#B4D2A7','#54937C','#28594E'],
    cap:'M110 12 H72 Q67 23 53 23 Q23 23 20 49 Q3 60 9 72 Q6 89 22 95 Q27 123 54 123 Q72 122 76 132 H110',
    ornament:fretDisk,rail:'fret'}
];

function railDetail(kind) {
  let pattern='';
  if (kind==='beads')
    for(let x=116;x<890;x+=12) pattern+=circle(x,14.8,1.25,'url(#metal)');
  if (kind==='scale')
    for(let x=116;x<890;x+=9) pattern+=line(`M${x} 12.4v${(x-116)%36===0?4.2:2.1}`,.9);
  if (kind==='petal')
    for(let x=129;x<885;x+=82)
      pattern+=face(`M${x-9} 12q8 -4 18 0q-9 4 -18 0Z`,'url(#enamel)')+circle(x,12,1.2,'#FBE7DE');
  if (kind==='wave')
    for(let x=110;x<890;x+=78) pattern+=line(`M${x} 12q19 -6 39 0t39 0`,1.3);
  if (kind==='fret')
    for(let x=118;x<884;x+=42) pattern+=line(`M${x} 15h12v-3h-6v1h25`,1);
  return pattern+group('translate(0 144) scale(1 -1)',pattern);
}
function svgFrame(f) {
  const [shade,lit,middle,glint]=f.metal, [light,body,deep]=f.jewel;
  const defs=`<defs><linearGradient id="metal" x2=".38" y2="1" gradientUnits="objectBoundingBox">
    <stop stop-color="${shade}"/><stop offset=".20" stop-color="${lit}"/><stop offset=".37" stop-color="${middle}"/>
    <stop offset=".53" stop-color="${glint}"/><stop offset=".82" stop-color="${shade}"/><stop offset="1" stop-color="${lit}"/></linearGradient>
    <linearGradient id="enamel" x2=".85" y2="1"><stop stop-color="${light}"/><stop offset=".42" stop-color="${body}"/><stop offset="1" stop-color="${deep}"/></linearGradient>
    <radialGradient id="stone" cx=".35" cy=".28" r=".76"><stop stop-color="${light}"/><stop offset=".41" stop-color="${body}"/><stop offset="1" stop-color="${deep}"/></radialGradient></defs>`;
  const mirror=s=>s+group('translate(1000 0) scale(-1 1)',s);
  const rails='M110 12H890 M110 132H890';
  // Straight horizontal paths have zero object-bounding height: use solid layered rails.
  const metalRails=line(rails,6.5,shade)+line(rails,4.1,middle)+line(rails,1.65,lit)+
    line('M110 16H890 M110 128H890',.95,glint);
  const borders=line(f.cap,7.5,shade)+line(f.cap,5)+line(f.cap,1.1,glint);
  const mask=mirror(`<path d="${f.cap} Z" fill="white"/>`)+'<rect x="109.5" y="12" width="781" height="120" fill="white"/>';
  return `<svg xmlns="http://www.w3.org/2000/svg" width="1000" height="288">${defs}${metalRails}${railDetail(f.rail)}${mirror(borders+f.ornament())}${group('translate(0 144)',mask)}</svg>`;
}
async function main() {
  for(const f of frames) {
    await sharp(Buffer.from(svgFrame(f)),{density:108}).webp({lossless:true}).toFile(path.join(destination,'plate_frame_'+f.id+'.webp'));
  }
}
main().catch(err=>{console.error(err);process.exitCode=1;});
