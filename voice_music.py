import speech_recognition as sr
import ctypes
import time

VK_NEXT = 0xB0
VK_PREV = 0xB1
VK_PLAY = 0xB3
VK_VOL_UP = 0xAF
VK_VOL_DOWN = 0xAE

def press(vk):
    ctypes.windll.user32.keybd_event(vk, 0, 0, 0)
    ctypes.windll.user32.keybd_event(vk, 0, 2, 0)

r = sr.Recognizer()
mic = sr.Microphone()

print("Говори: дальше, назад, стоп, громче, тише")

with mic as source:
    r.adjust_for_ambient_noise(source)
    while True:
        try:
            audio = r.listen(source, timeout=5, phrase_time_limit=3)
            text = r.recognize_google(audio, language='ru-RU').lower()
            print("Ты:", text)
            if "дальше" in text or "следующ" in text:
                press(VK_NEXT)
            elif "назад" in text or "предыдущ" in text:
                press(VK_PREV)
            elif "стоп" in text or "пауза" in text:
                press(VK_PLAY)
            elif "громче" in text:
                press(VK_VOL_UP)
            elif "тише" in text:
                press(VK_VOL_DOWN)
        except sr.WaitTimeoutError:
            pass
        except sr.UnknownValueError:
            pass
        except Exception as e:
            print("Ошибка:", e)
            time.sleep(1)
