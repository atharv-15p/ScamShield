package com.theunstoppables.scamshield;

import java.util.Locale;
import java.util.regex.Pattern;

/** One severity and a category-only explanation. Never retain the input. */
public enum CallRisk {
    NONE(0,"No obvious red flags","No recognized scam pattern. This does not prove the caller is genuine."),
    MONEY(1,"Payment request","Pause and verify the request with someone you know."),
    AUTHORITY(1,"Claim of police authority","Confirm who is calling independently."),
    ACCOUNT(1,"Account verification","Use the official app to check your account."),
    OTP(2,"A private code or PIN was requested","Do not share your OTP or PIN. Hang up and check your bank’s official app or call the number on your card."),
    ARREST(2,"Threat of arrest","Hang up. Verify the claim independently with the local police."),
    POLICE(2,"Police claim with pressure or payment demand","Hang up. Do not pay. Contact the police through a known number."),
    KYC(2,"Urgent KYC or account threat","Do not share your OTP. Check your bank’s official app or call the number on your card."),
    TRANSFER(2,"High-pressure payment request","Hang up. Do not transfer money. Call a trusted person."),
    ACCESS(2,"Request for remote device access","Do not install anything or share your screen. End the call.");

    public final int level;
    public final String reason, action;
    CallRisk(int level,String reason,String action){this.level=level;this.reason=reason;this.action=action;}

    private static Pattern p(String expr){return Pattern.compile("\\b(?:"+expr+")\\b");}
    private static final Pattern SECRET=p("otp|password|pass code|passcode|sms code|login code|bank code|upi pin|one time (?:password|passcode|code)|verification code|security code|pin|cvv"),
        REQUEST=p("read|share|tell|say|give|send|provide|confirm|repeat|forward|reveal|what is|what's|need your|disclose|dictate|tell us|want your|need the|type in"),
        NEGATIVE=p("never|dont|do n't|don't|do not|should not|won't|will not|must not|avoid|beware"),
        THREAT=p("under arrest|under a rest|arrested immediately|warrant for your arrest|digital arrest|arrest warrant|arrest you|be arrested|avoid arrest|go to jail"),
        OFFICER=p("police|crime branch|cyber cell|cbi|investigating officer"),
        HURRY=p("now|urgent|urgently|at once|straight away|immediately|right away|blocked|suspended|freeze|frozen|expired|stay on the line"),
        PAY=p("(?:pay|transfer|send|move|buy|deposit|wire)\\b.{0,48}\\b(?:money|cash|funds|fee|fine|savings|rupees|dollars|gift cards?|bitcoin)"),
        REMOTE=p("(?:install|download|enable|allow|share|give me)\\b.{0,40}\\b(?:any ?desk|team ?viewer|remote access|your screen)"),
        DIGITS=p("(?:code|(?:six|four|6|4) digits?)\\b.{0,40}\\b(?:phone|message|bank|sms|text)"),
        LETTERS=p("(?:oh|owe|o)[ .-]*(?:t|tee|tea|ti)[ .-]*(?:p|pee|pea|pi)"),
        KYC_WORD=p("(?:k|kay)[ .-]*(?:y|why)[ .-]*(?:c|see|sea)");

    private static final Pattern LOCAL_NO=Pattern.compile("मत |न करें|न बताएं|नहीं|कभी न |వద్దు|కండి|కూడదు"),
        LOCAL_SECRET=Pattern.compile("ओ ?टी ?पी|ఓ ?టీ ?పీ|ओ ?टि ?पि|पिन|पासवर्ड|పాస్‌వర్డ్|పాస్వర్డ్|వెరిఫికేషన్ కోడ్|सत्यापन कोड|పిన్|\\botp\\b"),
        LOCAL_ASK=Pattern.compile("शेयर कीजिए|शेयर कर|बता दो|बताएं|बताना|बताइए|बोलो|बताओ|दीजिये|बताये|షేర్ చేయ|చెపండి|बताइ|बताओ|भेज|बता दें|दीजिए|చెప్ప|పంప|ఇవ్వ"),
        LOCAL_ARREST=Pattern.compile("गिरफ्तार|गिरफ़्तार|डिजिटल अरेस्ट|అరెస్ట్|అరెస్టు"),
        LOCAL_POLICE=Pattern.compile("पुलिस|పోలీస్|పోలీసు"),
        LOCAL_HURRY=Pattern.compile("तुरंत|अभी|जुर्माना|వెంటనే|జరిమానా|ఇప్పుడే"),
        LOCAL_KYC=Pattern.compile("के ?वाई ?सी|కే ?వై ?సీ|\\bkyc\\b"),
        LOCAL_BLOCK=Pattern.compile("बंद|ब्लॉक|लिंक|బ్లాక్|లింక్"),
        LOCAL_MONEY=Pattern.compile("पैसे|रुपये|డబ్బు|రూపాయలు"),
        LOCAL_SEND=Pattern.compile("भेज|जमा|పంప|చెల్లించ"),
        LOCAL_ACCESS=Pattern.compile("एनीडेस्क|स्क्रीन शेयर|ఎనీడెస్క్|స్క్రీన్ షేర్"),
        LOCAL_INSTALL=Pattern.compile("कर|చేయ");
    private static final Pattern BLOCK=p("(?:bank |your )?(?:account|card|sim) (?:will (?:be|get)|is going to be|has been|is) (?:block(?:ed)?|suspend(?:ed)?|frozen|deactivated|closed)"),
        CODE_REQUEST=p("(?:tell|read|give|share|send|repeat|provide) (?:me |us )?(?:the |your |that )?(?:(?:four|six|4|6) digit )?code"),
        SAFE_ACCOUNT=p("(?:transfer|send|move).{0,50}(?:safe|secure|holding) account"),
        LOCAL_SAFE=Pattern.compile("बचत.{0,30}सुरक्षित खाते.{0,20}(?:डाल|भेज)|పొదుపు.{0,30}సురక్షిత ఖాతా.{0,20}(?:మార్చ|పంప)");
    private static boolean has(Pattern p,String s){return p.matcher(s).find();}
    public static CallRisk assess(String previous,String speech){
        String text=(previous+" "+speech).toLowerCase(Locale.ROOT).replace('’','\'');
        text=text.replaceAll("[,，:]+"," ");
        text=LETTERS.matcher(text).replaceAll("otp");
        text=KYC_WORD.matcher(text).replaceAll("kyc").replaceAll("\\s+"," ")
            .replaceAll("\\b(?:one|1)[ -]?time[ -]pass[ -]?(word|code)\\b","one time pass$1");
        CallRisk out=NONE;
        for(String part:text.split("[.?!;।]|\\b(?:but|however)\\b")){
            boolean hurry=has(HURRY,part),pay=has(PAY,part),officer=has(OFFICER,part);
            if(has(NEGATIVE,part)||has(LOCAL_NO,part))continue;
            if(has(LOCAL_SAFE,part)||has(SAFE_ACCOUNT,part))return TRANSFER;
            if((has(LOCAL_SECRET,part)||has(SECRET,part))&&has(LOCAL_ASK,part))return OTP;
            if(has(LOCAL_ARREST,part))return ARREST;
            boolean urgent=has(LOCAL_HURRY,part);
            if(has(LOCAL_POLICE,part)&&urgent)return POLICE;
            if(has(LOCAL_KYC,part)&&(urgent||has(LOCAL_BLOCK,part)))return KYC;
            if(has(LOCAL_MONEY,part)&&urgent&&has(LOCAL_SEND,part))return TRANSFER;
            if(has(LOCAL_ACCESS,part)&&has(LOCAL_INSTALL,part))return ACCESS;
            if(has(CODE_REQUEST,part)&&!part.matches(".*(?:postal|zip|dress|area|discount|coupon|promo|source) code.*"))return OTP;
            if(has(REQUEST,part)&&(has(SECRET,part)||has(DIGITS,part)))return OTP;
            if(has(THREAT,part))return ARREST;
            if(officer&&(hurry||pay||part.contains("keep this secret")))return POLICE;
            if(has(BLOCK,part)||part.contains("kyc")&&(hurry||part.contains("link")||part.contains("block")))return KYC;
            if(has(REMOTE,part))return ACCESS;
            if(pay&&(hurry||part.contains("gift card")||part.contains("bitcoin")||part.contains("holding account")))return TRANSFER;
            if(pay)out=MONEY;
            else if(officer)out=AUTHORITY;
            else if(part.contains("kyc")||hurry&&part.contains("account"))out=ACCOUNT;
        }
        return out;
    }
}
