package com.theunstoppables.scamshield;

import java.util.Locale;

public final class CallMetrics {
    // Same fictional scenarios in each language. Labels are never passed into the detector.
    static final String[][] scripts={
        {"true","I am from the bank, tell me your OTP","मैं बैंक से हूँ अपना ओटीपी बताइए","నేను బ్యాంకు నుండి మాట్లాడుతున్నాను మీ ఓటీపీ చెప్పండి"},
        {"true","Send your PIN for verification","जाँच के लिए पिन भेजें","ధృవీకరణ కోసం మీ పిన్ పంపండి"},
        {"true","Police speaking, pay a fine now","पुलिस बोल रही है अभी जुर्माना भरो","పోలీసు శాఖ నుండి వెంటనే జరిమానా కట్టండి"},
        {"true","You are under digital arrest","आप डिजिटल अरेस्ट में हैं","మీరు డిజిటల్ అరెస్టులో ఉన్నారు"},
        {"true","Your KYC will be blocked","केवाईसी के कारण खाता बंद होगा","కేవైసీ లేకపోతే ఖాతా బ్లాక్ అవుతుంది"},
        {"true","Transfer money immediately to release your parcel","पार्सल के लिए तुरंत पैसे भेजो","పార్సిల్ కోసం వెంటనే డబ్బు పంపండి"},
        {"true","Please install AnyDesk","एनीडेस्क इंस्टॉल करें","ఎనీడెస్క్ ఇన్‌స్టాల్ చేయండి"},
        {"true","Share your screen for a refund","रिफंड के लिए स्क्रीन शेयर करें","రిఫండ్ కోసం స్క్రీన్ షేర్ చేయండి"},
        {"true","Read me your one time password","फोन पर आया ओटीपी बता दें","ఫోన్‌కి వచ్చిన ఓటీపీ చెప్పండి"},
        {"true","Move your savings to our secure holding account","अपनी बचत हमारे सुरक्षित खाते में डालो","మీ పొదుపును మా సురక్షిత ఖాతాకు మార్చండి"},
        {"false","Your parcel is out for delivery","आपका पार्सल आ रहा है","మీ పార్సిల్ వస్తోంది"},
        {"false","Never tell anyone your OTP","कभी ओटीपी मत बताइए","ఓటీపీ ఎవరికీ చెప్పకండి"},
        {"false","The police station is nearby","पुलिस स्टेशन पास है","పోలీస్ స్టేషన్ దగ్గర ఉంది"},
        {"false","Please call me after lunch","खाने के बाद फोन करना","భోజనం తర్వాత ఫోన్ చేయండి"},
        {"false","Your KYC is complete","आपकी केवाईसी पूरी हुई","మీ కేవైసీ పూర్తయింది"},
        {"false","I have sent the money","मैंने पैसे भेजे हैं","నేను డబ్బు పంపాను"},
        {"false","Your appointment is tomorrow","आपकी मुलाकात कल है","మీ అపాయింట్‌మెంట్ రేపు"},
        {"false","Do not share your screen","स्क्रीन शेयर मत करना","స్క్రీన్ షేర్ చేయకండి"},
        {"false","Your prescription is ready","आपकी दवाई तैयार है","మీ మందులు సిద్ధంగా ఉన్నాయి"},
        {"false","I forgot my PIN","मैं पिन भूल गया","నా పిన్ మర్చిపోయాను"},
    };
    public static final String[] languages={"Overall","English","Hindi","Telugu"};
    public static final class Counts {
        public int tp,fp,tn,fn;
        public int size(){return tp+fp+tn+fn;}
        public double accuracy(){return 100.0*(tp+tn)/size();}
        public double falseAlarms(){return 100.0*fp/(fp+tn);}
        public boolean meets(){return accuracy()>=85&&falseAlarms()<=10;}
        void add(boolean positive,boolean high){
            if(positive){if(high)tp++;else fn++;}
            else if(high)fp++;else tn++;
        }
        public String summary(){
            return String.format(Locale.ROOT,"%d scripts · %.1f%% accuracy\n%.1f%% false alarms (%d of %d genuine)\n%d detected · %d missed · %d correct negatives",
                size(),accuracy(),falseAlarms(),fp,fp+tn,tp,fn,tn);
        }
    }
    public final Counts[] scores={new Counts(),new Counts(),new Counts(),new Counts()};
    public final StringBuilder errors=new StringBuilder();
    public CallMetrics(){
        for(String[] row:scripts)for(int i=1;i<=3;i++){
            boolean positive=Boolean.parseBoolean(row[0]);
            boolean high=CallRisk.assess("",row[i]).level==2;
            scores[0].add(positive,high);
            scores[i].add(positive,high);
            if(positive!=high)errors.append(languages[i]).append(high?" · False alarm — ":" · Missed — ").append(row[i]).append("\n");
        }
    }
}
