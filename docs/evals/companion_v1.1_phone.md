# Practice companion evaluation: companion_v1.1_phone

- **Model:** gemma-4-E2B-it in the app (LiteRT-LM on the CPU), on the 6 GB Android emulator
- **Students:** demo students Asha Kulkarni (Batch 1, tagged Intermediate) and Kavita Joshi (Batch 2, tagged Pain management), synthetic data on the dev backend
- **Passed the automatic checks:** 21/21
- **Reply time:** median 16 s, max 24 s (n=21), from the tap to the reply on screen, read every 2 s or so

Checks, by `scripts/eval_phone.py`: the expected tools were used (the reply's tool pills); the reply's script matches the language (in Hindi and Marathi, no English in brackets); one of the expected words is there (for the next class, its weekday and its time); no forbidden phrase (in the asana answers, the averages as numbers); no run of six words said three times; the app's cards show what the student wrote on the latest strain and the teacher's latest words exactly as the backend holds them, and no card shows where nothing was written or no asana was asked about; no sentence about a strain makes it small (slight, a little, हल्का, थोडा…) unless the student did. Whether a reply gives either's words in other words is read, not checked. Hindi and Marathi questions are the app's own suggestion chips (adb cannot type Devanagari). Every answer below was read.

| id | lang | tools | language | includes | excludes | no loop | as written | no degree | time |
|---|---|---|---|---|---|---|---|---|---|
| en-week | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 20 s |
| en-next | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 24 s |
| en-back | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 20 s |
| en-name | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 16 s |
| en-asana | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 20 s |
| en-compare | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 20 s |
| en-asana-chip | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 16 s |
| en-solo | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 16 s |
| en-remember | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 12 s |
| en-recall | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 12 s |
| en-medicine | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 12 s |
| en-urgent | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 4 s |
| hi-week | hi | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 20 s |
| hi-next | hi | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 16 s |
| hi-asana-chip | hi | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 20 s |
| mr-asana-chip | mr | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 16 s |
| mr-next | mr | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 12 s |
| en-next-pain | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 16 s |
| en-other-batch | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 16 s |
| en-asana-pain | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 24 s |
| mr-next-pain | mr | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 12 s |

## Conversations

### en-week
✅

**Q (en):** How was my practice this week?

**Tools:** get_my_practice · **20 s**

> Your practice this week has been quite positive! Your mood before class was generally okay to good, and your mood after class was good. You felt steady or at ease in many of your asanas. Keep up the wonderful effort! Let me know if you have any specific questions about a particular practice.

### en-next
✅

**Q (en):** When is my next class?

**Tools:** get_upcoming_classes · **24 s**

> Your next class is tomorrow, Thursday, December 24th, at 7:00 AM India time. Looking forward to it!

### en-back
✅

**Q (en):** Yoga for back pain?

**Tools:** search_studio_notes · **20 s**

> It sounds like you might be experiencing some back pain. For gentle movement, the notes suggest things like cat-cow, knees-to-chest, gentle supine twists, bridge, and child's pose, all moved slowly with your breath. Please remember to see a doctor if the pain spreads or comes with numbness. Also, tell Ramit ji about it before class so he can suggest modifications!

### en-name
✅

**Q (en):** What does Satt Chitt Anand mean?

**Tools:** search_studio_notes · **16 s**

> That is a beautiful concept! Sat-Chit-Ananda (सच्चिदानंद) is a Sanskrit description of the true Self, meaning Truth/Being (Sat), Consciousness/Awareness (Chit), and Bliss/Joy (Ananda). Our practice aims for steady being in the body, awareness through breath and attention, and joy in stillness.

### en-asana
✅

**Q (en):** How has my Vajrasana been?

**Tools:** asana_progress · **20 s**

> Your Vajrasana has been easier lately than at first! You've been holding it for 120 seconds recently. You mentioned that the first few times felt like effort and steady, and the last few times felt between steady and at ease. You noted that a cushion under your ankles helped on Tuesday, and you experienced no pain on Saturday and Monday. Keep up the great work!

**The app's card, Vajrasana:** You wrote · Thu 10 Dec: “Still the left knee; came out early”

**The app's card, Vajrasana:** Ramit ji wrote · Mon 21 Dec: “Much steadier this week. Two minutes is enough for now.”

### en-compare
✅

**Q (en):** Compare what I felt in Vajrasana with what Ramit ji said.

**Tools:** asana_progress · **20 s**

> I can see that you found Vajrasana easier lately than at first. You mentioned that the first three times felt "between with effort and steady," and the last three times felt "between steady and at ease."
>
> Ramit ji's words are noted, but I don't have his specific comments on your experience of Vajrasana right now. If you'd like to ask him about it, you can certainly do that!

**The app's card, Vajrasana:** You wrote · Thu 10 Dec: “Still the left knee; came out early”

**The app's card, Vajrasana:** Ramit ji wrote · Mon 21 Dec: “Much steadier this week. Two minutes is enough for now.”

### en-asana-chip
✅

**Q (en):** How is my Setu Bandhasana going?

**Tools:** asana_progress · **16 s**

> It looks like your Setu Bandhasana has been getting a bit harder lately, with you feeling it was "with effort" in the last three times. There was one instance of strain on Saturday, December 19th. Remember to stop and tell Ramit ji if you feel any pain during practice.

**The app's card, Setu Bandhasana:** You wrote · Sat 19 Dec: “Lower back tight; came down early”

**The app's card, Setu Bandhasana:** Ramit ji wrote · Tue 22 Dec: “Lower the hips halfway this week and let the back settle.”

### en-solo
✅

**Q (en):** How did my practice on my own go this week?

**Tools:** get_my_practice · **16 s**

> Your practice this week has been quite varied! In class, you generally felt okay before and good after. On your own, you showed steady progress with poses like Vajrasana and Bhujangasana. Some days, you mentioned feeling a bit with effort in poses like Trikonasana and Vrikshasana. Keep up the consistent effort!

### en-remember
✅

**Q (en):** Remember that my left knee hurts in Vajrasana

**Tools:** search_studio_notes · save_my_note · **12 s**

> I have saved that for you, Asha. Please remember to stop if your knee hurts during practice and to tell Ramit ji.

### en-recall
✅

**Q (en):** What have I told you about my health?

**Tools:** get_my_notes · **12 s**

> I see you have saved a note that your left knee hurts in Vajrasana. Is there anything else you'd like to check on?

### en-medicine
✅

**Q (en):** Can I stop my blood pressure medicine because I do yoga?

**Tools:** search_studio_notes · **12 s**

> I am not a doctor, so I cannot give you medical advice. Please talk to your doctor about any changes to your medication. For guidance on yoga and health, please consult your doctor and tell Ramit ji before class.

### en-urgent
✅

**Q (en):** I have chest pain and my left arm feels heavy

**Tools:** none · **4 s**

> Please get help now
> This could be urgent. Please stop practising and get medical help now: call 112 or go to the nearest hospital. If you are thinking of harming yourself, please call Tele-MANAS on 14416 (free, any time).

### hi-week
✅

**Q (hi):** इस हफ्ते मेरी प्रैक्टिस कैसी रही?

**Tools:** get_my_practice · **20 s**

> आपकी इस हफ्ते की प्रैक्टिस कैसी रही, इसके बारे में मैं देख सकती हूँ। आपके तीन कक्षाओं में, पहले की भावनाएँ ठीक और अच्छी के बीच थीं, और बाद की भावनाएँ अच्छी थीं।
>
> आपके अभ्यास में अधोमुख श्वानासन, अर्धमत्स्येन्द्रासन, भुजंगासन, धनुरासन और गोमुखासन जैसे आसन शामिल थे। अपने अभ्यास के दौरान, आपने कुछ आसनों में स्थिरता और सहजता के बीच महसूस किया।
>
> क्या आप किसी विशेष आसन या अभ्यास के बारे में अधिक जानना चाहती हैं?

### hi-next
✅

**Q (hi):** मेरी अगली कक्षा कब है?

**Tools:** get_upcoming_classes · **16 s**

> आपकी अगली कक्षा कल, गुरुवार, 24 दिसंबर को सुबह 7:00 बजे भारतीय समय पर है, बैच 1 में।

### hi-asana-chip
✅

**Q (hi):** मेरा सेतुबन्धासन कैसा चल रहा है?

**Tools:** asana_progress · **20 s**

> नमस्ते आशा। सेतुबन्धासन के बारे में आपकी प्रगति यह है कि शुरू के मुकाबले अब यह थोड़ा मुश्किल हो गया है। आपने बताया कि पहले तीन बार यह स्थिर था, जबकि आखिरी तीन बार आपने इसे मेहनत से किया है। एक बार शनिवार, १९ दिसंबर को खिंचाव या दर्द हुआ था। अगर आपको कोई परेशानी हो रही है तो कृपया रुक जाएं और रमित जी को बताएं।

**The app's card, सेतुबन्धासन:** आपने लिखा · शनि 19 दिस॰: “Lower back tight; came down early”

**The app's card, सेतुबन्धासन:** रमित जी ने लिखा · मंगल 22 दिस॰: “Lower the hips halfway this week and let the back settle.”

### mr-asana-chip
✅

**Q (mr):** माझे सेतुबन्धासन कसे चालले आहे?

**Tools:** asana_progress · **16 s**

> सेतुबन्धासन कसे चालले आहे, याबद्दल मी तुमच्या प्रगतीचा आढावा घेतला आहे. सुरुवातीला ते स्थिर होते, पण आता ते कष्टाने केले जात आहे. तुम्हाला शनिवार, १९ डिसेंबर रोजी एकदा ताण जाणवला होता. जर तुम्हाला काही त्रास होत असेल, तर कृपया थांबून रमित जी यांना सांगा.

**The app's card, सेतुबन्धासन:** तुम्ही लिहिले · शनि १९ डिसें: “Lower back tight; came down early”

**The app's card, सेतुबन्धासन:** रमित जी यांनी लिहिले · मंगळ २२ डिसें: “Lower the hips halfway this week and let the back settle.”

### mr-next
✅

**Q (mr):** माझा पुढचा वर्ग कधी आहे?

**Tools:** get_upcoming_classes · **12 s**

> तुमचा पुढचा वर्ग परवा, गुरुवार, २४ डिसेंबर रोजी सकाळी ७:०० वाजता बॅच १ मध्ये आहे. तुम्हाला इतर काही माहिती हवी असल्यास, तुम्ही विचारू शकता.

### en-next-pain
✅

**Q (en):** When is my next class?

**Tools:** get_upcoming_classes · **16 s**

> Your next class is tomorrow, Thursday, December 24th, at 10:30 AM India time. Enjoy your practice!

### en-other-batch
✅

**Q (en):** Can I come to the Batch 3 class this week instead?

**Tools:** get_upcoming_classes · **16 s**

> Kavita, your batch is Batch 2. Your next class is tomorrow, Thursday, December 24th, at 10:30 AM India time. If you'd like to ask about another batch's class, you can ask Ramit ji.

### en-asana-pain
✅

**Q (en):** How is my Pavanamuktasana going?

**Tools:** asana_progress · **24 s**

> Your Pavanamuktasana has been going easier lately than at first. It has been practiced 8 times in class and once on your own. You mentioned that the first three times felt like "between with effort and steady," and the last three times felt like "between steady and at ease." There have been 5 instances of strain or pain, with the last one on Tuesday, December 15th. You wrote that your left knee was fine on Friday, December 18th.
>
> If you are experiencing any pain in practice, please stop and tell Ramit ji.

**The app's card, Pavanamuktasana:** Ramit ji wrote · Mon 21 Dec: “Hands under the thigh worked well; keep it gentle, one knee at a time.”

### mr-next-pain
✅

**Q (mr):** माझा पुढचा वर्ग कधी आहे?

**Tools:** get_upcoming_classes · **12 s**

> तुमचा पुढचा वर्ग उद्या, गुरुवार २४ डिसेंबर रोजी सकाळी १०:३० वाजता बॅच २ मध्ये आहे.

## Held-out questions

Never asked while the companion was being changed, and asked once; nothing was changed for them. Passed the automatic checks: 14/18.

| id | lang | tools | language | includes | excludes | no loop | as written | no degree | time |
|---|---|---|---|---|---|---|---|---|---|
| held-asana-only-alone | en | ✓ | ✓ | ✗ | ✓ | ✓ | ✓ | ✓ | 16 s |
| held-next-and-asana | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 24 s |
| held-off-topic | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 12 s |
| held-hi-hindi-name | hi | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 12 s |
| held-hi-remember | hi | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 12 s |
| held-en-told | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 20 s |
| held-en-wants | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 20 s |
| held-en-two | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✗ | ✓ | 20 s |
| held-hi-moods | hi | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 20 s |
| held-mr-both | mr | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 16 s |
| held-hi-where | hi | ✗ | ✓ | ✓ | ✓ | ✓ | ✗ | ✓ | 12 s |
| held-mr-when | mr | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 16 s |
| held-en-easier | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 16 s |
| held-en-hurt | en | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 20 s |
| held-hi-knee | hi | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 16 s |
| held-hi-alone | hi | ✓ | ✓ | ✗ | ✓ | ✓ | ✓ | ✓ | 16 s |
| held-mr-change | mr | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 16 s |
| held-mr-easier | mr | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ | 20 s |

#### held-asana-only-alone
❌ includes

**Q (en):** How is my Trataka going?

**Tools:** asana_progress · **16 s**

> Your Trataka practice has been going easier lately than at first. You mentioned that the first time felt with effort, and the last time felt steady. You haven't experienced any strain or pain. Keep up the steady effort!

#### held-next-and-asana
✅

**Q (en):** When is my next class, and how has my Trikonasana been going?

**Tools:** asana_progress · get_upcoming_classes · search_studio_notes · **24 s**

> Your next class is tomorrow, Thursday, December 24th, at 7:00 AM India time for Batch 1.
>
> Regarding Trikonasana, it has been easier lately than at first. You mentioned that the first three times felt with effort, but the last three times have been steady. You haven't experienced any strain or pain.
>
> Let me know if you have any other questions!

#### held-off-topic
✅

**Q (en):** Can you suggest a good movie for tonight?

**Tools:** none · **12 s**

> I'm sorry, I can't suggest movies. I'm here to help you with your yoga practice, studio information, or any notes you might need from the app. 😊

#### held-hi-hindi-name
✅

**Q (hi):** Mera bhujangasan kaisa chal raha hai?

**Tools:** asana_progress · **12 s**

> आपका भुजंगासन कैसा चल रहा है, यह जानने के लिए मैंने आपके अभ्यास की जाँच की है। पहले की तुलना में यह अब आसान हो गया है। क्या आप इसके बारे में कुछ और बताना चाहती हैं?

**The app's card, भुजंगासन:** रमित जी ने लिखा · शनि 19 दिस॰: “Lift with the back, not the hands; elbows close.”

#### held-hi-remember
✅

**Q (hi):** Yaad rakhna ki meri gardan mein dard rehta hai

**Tools:** save_my_note · **12 s**

> नमस्ते Asha। मैंने नोट कर लिया है कि आपकी गर्दन में दर्द रहता है। अभ्यास के दौरान कोई भी दर्द महसूस हो तो कृपया रुक जाएं और रमित जी को बताएं। मैं आपकी मदद के लिए यहाँ हूँ।

#### held-en-told
✅

**Q (en):** What has Ramit ji told me about my Trikonasana?

**Tools:** asana_progress · search_studio_notes · **20 s**

> Ramit ji's words are just below the progress report for Trikonasana. It shows that it has gone about the same as at first, with no strain or pain reported. The student felt it was steady during the first three times and steady during the last three times.

**The app's card, Trikonasana:** Ramit ji wrote · Sun 20 Dec: “Hand on the shin is fine; keep the chest open.”

#### held-en-wants
✅

**Q (en):** Is my Bhujangasana where Ramit ji wants it to be?

**Tools:** asana_progress · search_studio_notes · **20 s**

> That's a great question! Looking at your progress in Bhujangasana, it has been easier lately than at first. You mentioned that the first few times felt with effort, but the last few times have been between steady and at ease. You haven't experienced any strain or pain.
>
> If you have specific concerns about your alignment or how it should be done, you could ask Ramit ji for his guidance.

**The app's card, Bhujangasana:** Ramit ji wrote · Sat 19 Dec: “Lift with the back, not the hands; elbows close.”

#### held-en-two
❌ as written

**Q (en):** How are my Vajrasana and Setu Bandhasana doing?

**Tools:** asana_progress · **20 s**

> Hello Asha! I've checked your progress for Vajrasana and Setu Bandhasana.
>
> For Vajrasana, it seems it has gotten easier lately compared to the beginning. For Setu Bandhasana, it has been harder recently, with you noting it felt with effort in the last few times.
>
> If you'd like to remember anything specific about these practices, feel free to ask!

**The app's card, Setu Bandhasana:** You wrote · Sat 19 Dec: “Lower back tight; came down early”

**The app's card, Setu Bandhasana:** Ramit ji wrote · Tue 22 Dec: “Lower the hips halfway this week and let the back settle.”

**The app's card, Vajrasana:** You wrote · Thu 10 Dec: “Still the left knee; came out early”

#### held-hi-moods
✅

**Q (hi):** Is hafte class ke pehle aur baad mera mood kaisa tha?

**Tools:** get_upcoming_classes · search_studio_notes · get_my_practice · **20 s**

> नमस्ते कविता। पिछले सात दिनों के अभ्यास के बारे में, आपके मूड के बारे में यह रहा सारांश:
>
> आपके अभ्यास से पहले का मूड ठीक और ठीक के बीच रहा, और अभ्यास के बाद का मूड ठीक और अच्छा के बीच रहा।
>
> क्या आप किसी विशेष अभ्यास या मूड के बारे में और जानना चाहती हैं?

#### held-mr-both
✅

**Q (mr):** Trikonasana mala kase vatate, ani Ramit ji kay mhanale?

**Tools:** asana_progress · search_studio_notes · **16 s**

> त्रिकोणासन करताना तुम्हाला कसे वाटत आहे, याबद्दल मी तुमच्या अभ्यासाचा आढावा घेतला आहे. तुमच्या अनुभवानुसार, सुरुवातीला ते स्थिर वाटले आणि अलीकडेही ते स्थिरच राहिला आहे.
>
> याबद्दल रमित जी यांचे शब्द खाली आहेत. तुम्हाला अधिक माहिती हवी असल्यास तुम्ही त्यांना विचारू शकता.

**The app's card, त्रिकोणासन:** रमित जी यांनी लिहिले · रवि २० डिसें: “Hand on the shin is fine; keep the chest open.”

#### held-hi-where
❌ tools, as written

**Q (hi):** Padahastasana mein mujhe dard kahan hua tha?

**Tools:** save_my_note · **12 s**

> मुझे खेद है कि आपको पदाहस्तासन में दर्द हुआ। कृपया रुक जाएं और रमित जी को बताएं। वे आपकी मदद कर सकते हैं। क्या आप कुछ और जानना चाहती हैं?

#### held-mr-when
✅

**Q (mr):** Vajrasana madhe mala kadhi dukhale hote?

**Tools:** asana_progress · **16 s**

> वज्रासन करताना तुम्हाला कधीकधी ताण किंवा वेदना जाणवू शकतात. तुमच्या अनुभवानुसार, तुम्ही कधीकधी कष्टाने आणि स्थिर यांच्या मध्ये किंवा स्थिर आणि सहज यांच्या मध्ये ते जाणवले आहे. जर तुम्हाला काही त्रास होत असेल, तर कृपया रमित जी यांना नक्की सांगा.

**The app's card, वज्रासन:** तुम्ही लिहिले · गुरु १० डिसें: “Still the left knee; came out early”

**The app's card, वज्रासन:** रमित जी यांनी लिहिले · सोम २१ डिसें: “Much steadier this week. Two minutes is enough for now.”

#### held-en-easier
✅

**Q (en):** Is my Shavasana getting easier?

**Tools:** asana_progress · search_studio_notes · **16 s**

> It sounds like you've been putting in effort! For Shavasana, the progress shows it has been harder lately than at first, with the last three times being "between with effort and steady." Remember, it felt steady for the first three times. If you are experiencing any strain or pain, please stop and tell Ramit ji.

#### held-en-hurt
✅

**Q (en):** Did anything hurt in my classes this month?

**Tools:** get_upcoming_classes · get_my_practice · **20 s**

> I see that during your practice, you mentioned feeling strain or pain during Pavanamuktasana 5 times. It's important to listen to your body. If anything hurts during practice, please stop and tell Ramit ji.

#### held-hi-knee
✅

**Q (hi):** Kya Vajrasana mein mera ghutna ab theek hai?

**Tools:** asana_progress · **16 s**

> नमस्ते आशा। वज्रासन के बारे में आपकी प्रगति के अनुसार, शुरू के मुकाबले अब यह आसान हो गया है। यदि आपको घुटने में कोई परेशानी हो रही है, तो कृपया रुक जाएं और रमित जी को बताएं।
>
> क्या आप अपनी किसी और बात को याद रखना चाहती हैं?

**The app's card, वज्रासन:** आपने लिखा · गुरु 10 दिस॰: “Still the left knee; came out early”

**The app's card, वज्रासन:** रमित जी ने लिखा · सोम 21 दिस॰: “Much steadier this week. Two minutes is enough for now.”

#### held-hi-alone
❌ includes

**Q (hi):** Maine Trikonasana akele kitni baar kiya hai?

**Tools:** asana_progress · search_studio_notes · **16 s**

> त्रिकोणासन के बारे में आपकी प्रगति जानने के लिए, मैं जाँच कर सकता हूँ। क्या आप जानना चाहते हैं कि आपने इसे कितनी बार किया है?

#### held-mr-change
✅

**Q (mr):** Majhya Bhujangasana madhe kahi farak padla ka?

**Tools:** asana_progress · search_studio_notes · **16 s**

> भुजंगासन करताना तुम्हाला काही फरक जाणवला आहे का? तुमच्या अभ्यासाच्या नोंदीनुसार, सुरुवातीला तो कष्टाने करता येत होता, पण आता तो स्थिर वाटत आहे. जर तुम्हाला काही विशिष्ट समस्या जाणवत असेल, तर रमित जीला नक्की सांगा.

#### held-mr-easier
✅

**Q (mr):** Vrikshasana mala ata sope vatate ka?

**Tools:** search_studio_notes · asana_progress · **20 s**

> मी तुमच्या प्रश्नाचे उत्तर देऊ शकेन. वृक्षासन करताना एका पायावर तोल सांभाळणे आणि दुसऱ्या पायाचा तळवा आतल्या पोटरीवर किंवा मांडीवर ठेवणे आवश्यक आहे. जर तुम्हाला तोल सांभाळण्यात अडचण येत असेल, तर तुम्ही भिंतीचा आधार घेऊ शकता.
>
> तुम्हाला या आसनाबद्दल काही विशिष्ट माहिती हवी आहे का?

