// Station portraits. Render from the repository root with Node and @resvg/resvg-js.
const {Resvg}=require('@resvg/resvg-js')
const fs=require('node:fs')
const bank=require('../catalog/studio/bank.json')
const dir='catalog/studio/portraits'
fs.mkdirSync(dir,{recursive:true})
const palettes=[
'bd543f 222639 e9a17c b75239 203f4b eabf6c',
'89aca6 342336 f2b993 cd6357 923f43 f7dc9f',
'e1b564 532d35 f5c59c b96451 275963 f2e4be',
'313e54 d4764b f9bd97 bd5643 b64936 edc46a',
'4c837a 292435 b56a47 773c39 30344e f0a759',
'd49b8b 232439 965238 643340 21565e f0b141',
'3b5669 d5cabb f3ad87 bc5f4c 553743 eec579',
'9b4143 251f2a d6845c 9c453c 384856 f8d898',
'cdc0a6 763a39 e9a886 ad5146 545373 f5d4a0',
'84a1b7 363448 e5a375 a34e3b 8b372e f6c15f',
'db9a4c 27213b 804534 582d36 394763 ffe0ad',
'396567 eae2c1 e9a577 b15141 962e32 e9b767']
const hair=[
'M32 70Q17 52 28 31L20 34Q37 8 56 13L55 7Q76 16 92 9L86 19L103 15Q106 34 85 40L88 31Q68 48 52 40L45 59L40 53Z',
'M19 95Q25 88 20 64Q15 19 50 14Q76 0 94 24Q114 44 108 83L116 99L79 96L91 56L75 31Q67 54 38 62L45 89Z',
'M25 59C8 55 15 38 21 37Q14 17 35 19Q42 1 57 11C64 0 83 7 85 15Q101 9 102 26Q115 39 94 48Q94 38 86 37Q75 49 67 37Q56 52 46 41L41 58Z',
'M22 81L15 86L20 62C10 22 51 9 64 16Q105 6 105 53L113 95L84 94L91 58L87 41L80 50L81 35L70 48L72 32Q63 48 42 52L46 42Z',
'M21 88Q29 73 22 58C11 16 54 3 66 16Q91 0 102 38L92 49Q88 32 72 26Q68 48 41 59Q57 81 39 98Z',
'M36 59L25 53L18 59L24 45L13 47L26 30L22 24L39 26L39 16L55 21L72 13L65 23L101 12L96 23L110 22L89 40L91 32L50 40L42 61Z',
'M24 70C5 62 13 40 22 38C15 15 47 6 58 16C78 -5 109 10 104 31C126 50 99 72 108 92L86 91L93 62L88 40Q74 45 63 32Q57 56 36 59L50 96L17 94Z',
'M29 60C14 26 49 12 61 19Q82 13 95 36L83 31Q56 17 45 46L40 61Z']
const heads=['M41 39L75 24L92 38L94 57L91 80L75 94L49 85L37 67Z','M37 39Q68 10 93 38L96 62Q96 80 74 94Q44 90 38 61Z','M37 43L68 23L91 38L95 66L83 91Q52 96 40 69Z','M34 38L69 25L91 35L98 72L84 94L52 89L34 64Z']
const cast=[
'0031','1312','2413','5504','4725','6731','5110','9234','8316','1417','3012','6214','6735','4413',
'4021','1115','3501','9500','6412','0214','7733','3416','6317','3112','7514','4613','2315','0735','9203','5501','6414','4025','1116','9505','8314','2417','5212','2731','6734','7510','3113','5615','6204','1416','9312','3617']
function picture(i) {
 const [p,h,j,a]=cast[i].split('').map(Number)
 const [bg,hairTone,skin,shade,coat,gold]=palettes[(i===10?11:i===26?10:p)].split(' ').map(c=>'#'+c)
 const ink='#201d2b', paper='#ffebcc'
 let out='<svg xmlns="http://www.w3.org/2000/svg" width="640" height="640" viewBox="0 0 128 128">'
 const path=(d,c=ink,w=0)=>out+='<path d="'+d+'" fill="'+c+'" stroke="'+ink+'" stroke-width="'+w+'" stroke-linejoin="round"/>'
 const dot=(x,y,r,c,w=0)=>out+='<circle cx="'+x+'" cy="'+y+'" r="'+r+'" fill="'+c+'" stroke="'+ink+'" stroke-width="'+w+'"/>'
 path('M0 0H128V128H0Z',bg)
 out+='<g transform="'+(i%3===1?'translate(128 0) scale(-1 1)':'')+'">'
 path(['M-10 89L132 21V42L0 117Z','M26 0H40L20 128H6Z','M0 0L45 0L116 128L90 128Z'][i%3],gold)
 if(a===2||a===6)dot(35,25,20,hairTone,2)
 path(hair[h],hairTone,3)
 path('M42 67L77 80L78 102L58 115L33 101Z',skin,2)
 path('M42 67L77 80L71 102L40 83Z',shade)
 path('M-3 129Q7 105 39 95L54 105L77 98Q113 99 133 131Z',coat,3)
 path('M20 133L33 91L58 107L79 94L101 130Z',ink)
 path(['M29 90L68 109L78 97L94 104L69 134L49 113L51 122L18 101Z','M25 86L67 107L84 92L98 107L59 128L20 105Z','M26 101L40 94L64 106L80 95L90 99L70 114L60 108L50 122Z'][a%3],a%2?coat:gold,2)
 path('M25 106L59 119L39 115L45 129L35 123Z')
 if(a%3===1)path('M28 94L66 111L89 100L66 115Z',gold)
 out+='<g transform="rotate('+([-5,2,-9,6,0][i%5])+' 64 70)">'
 path(heads[j],skin,2.4)
 path('M38 43L71 29L49 53L54 67L48 68L64 87L78 91L58 88L39 71Z',shade)
 path('M49 68C29 77 25 46 40 54L47 60',skin,2)
 path('M36 58Q42 59 43 66L39 62Z')
 path('M50 67L66 66L57 71Z M88 64L94 63L92 68Z',shade)
 if(a===1||a===5)path('M45 68L64 82L78 78L88 81L94 71L90 90L76 99L53 90Z',hairTone,1.3)
 const thick=j===3||a===1
 path(thick?'M49 49L55 44L71 49L69 52Z M81 48L93 42L94 47Z':'M48 51Q55 40 70 48L60 46Z M81 46Q89 40 94 45L89 44Z')
 for(const [x,y,r] of [[60,56,10],[87,54,7]]) {
   out+='<g transform="translate('+x+' '+y+') scale('+r/10+' '+(thick?.78:1)+')">'
   path('M-10 0Q-1 -8 10 0Q-1 7 -10 0Z',paper)
   dot(i%4===0?-1:3,0,3.55,ink);dot(i%4===0?0:4,-1,1,paper)
   path('M-13 -4L-9 -3Q0 -8 11 0Q0 -5 -8 1Z')
   out+='</g>'
 }
 path('M76 51L85 67L75 70L70 66L78 66Z',shade)
 path('M79 57L85 67L78 69L83 66Z M71 67L76 69L71 69Z')
 path(['M63 73Q76 78 87 73Q75 83 63 73Z','M63 75L85 74L77 77Z','M65 76Q76 72 83 75L78 78Z','M64 72Q71 77 84 74Q68 81 64 72Z'][i%4])
 path('M72 80L81 79L76 82Z',shade)
 if(a===4||a===0) {dot(60,56,12,'none',2);dot(88,54,10,'none',2);path('M71 54L79 52M48 53L36 51','none',2)}
 if(a===6||a===3||a===2){dot(40,70,3,gold,1);path('M40 72L44 80L38 87L36 79Z',gold,1)}
 if(a===7||a===2) for(const [x,y] of [[56,64],[59,67],[63,64],[67,65],[90,62]])dot(x,y,.75,ink)
 // Cut the fringe along the temple.
 out+='<clipPath id="fringe"><path d="M5 -2H120V43L73 43L47 54L15 51Z"/></clipPath><g clip-path="url(#fringe)">'
 path(hair[h],hairTone,2)
 path('M28 37Q41 16 62 20Q44 21 28 37M30 40L44 29L38 36Z',bg)
 out+='</g>'
 if(a===5||a===7){path('M21 43Q24 5 67 8Q97 9 103 34L56 40Z',coat,2);path('M20 42L98 29L113 35L28 50Z',gold,2)}
 if(a===0||a===3){path('M30 55Q11 16 64 11Q80 11 87 24','none',4);dot(34,58,12,ink);dot(33,57,9,coat);path('M29 50L33 63L37 61L34 49Z',gold)}
 return out+'</g></g></svg>'
}
bank.voices.forEach((v,i)=>fs.writeFileSync(dir+'/'+v.id+'.png',new Resvg(picture(i)).render().asPng()))
