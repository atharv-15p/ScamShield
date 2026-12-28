package com.theunstoppables.scamshield;

import static com.theunstoppables.scamshield.CallRisk.*;

public final class CallChecks {
    private static int checks;
    static void expect(CallRisk risk,String words){expect(risk,"",words);}
    static void expect(CallRisk risk,String previous,String words){
        CallRisk actual=CallRisk.assess(previous,words);
        if(actual!=risk||actual.action.isEmpty()||actual.reason.isEmpty())
            throw new AssertionError("Case "+(checks+1)+" expected "+risk+" got "+actual);
        checks++;
    }
    public static void main(String[] args){
        expect(NONE,"Your parcel will arrive this evening");
        expect(NONE,"Your OTP is for sign in, never share it with anyone");
        expect(NONE,"Do not send your PIN");
        expect(NONE,"Never share your","one time password");
        expect(NONE,"Don't install any desk");
        expect(NONE,"Your prescription is ready");
        expect(MONEY,"Can you send me some money");
        expect(AUTHORITY,"I'm calling from the police");
        expect(ACCOUNT,"We need to check your K Y C");
        expect(OTP,"Please give me the O T P");
        expect(OTP,"Please read your","one time password");
        expect(OTP,"Tell me your oh tee pee");
        expect(OTP,"Share your verification code now");
        expect(OTP,"Never disclose your PIN. But tell us your OTP");
        expect(OTP,"Tell me the six digits from your bank text");
        expect(POLICE,"This is the police. This is the crime branch pay a fine now");
        expect(ARREST,"You are under digital arrest");
        expect(ARREST,"We will arrest you");
        expect(KYC,"Your kay why see has expired");
        expect(KYC,"Your KYC","will be blocked");
        expect(TRANSFER,"Transfer money immediately");
        expect(TRANSFER,"Move your savings to a secure holding account");
        expect(ACCESS,"Please install AnyDesk for support");
        expect(ACCESS,"Share your screen with me");
        expect(OTP,"tell me the code");
        expect(OTP,"please share your owe tea pea");
        expect(OTP,"please read","your one time pass word");
        expect(KYC,"your bank account will be blocked");
        expect(NONE,"do not give me your password");
        expect(NONE,"please share your postal code");
        expect(NONE,"never tell us your bank code");
        expect(OTP,"ओ टी पी बताओ");
        expect(OTP,"ఓ టీ పీ చెప్పండి");
        expect(TRANSFER,"transfer your savings to a safe account");
        expect(NONE,"hello");
        expect(OTP,"अपना ओटी पी बता दो");
        expect(OTP,"మీ ఓటీ పీ చెప్పండి");
        expect(OTP,"otp शेयर कीजिए");
        expect(KYC,"आपकी के वाई सी ब्लॉक हो जाएगी");
        expect(NONE,"ओटीपी शेयर न करें");
        expect(NONE,"మీ ఓటీపీ చెప్పకండి");
        System.out.println("Passed "+checks+" scripted checks");
    }
}
