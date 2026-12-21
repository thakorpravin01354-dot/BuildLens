"""Smoke tests on an empty, disposable Android emulator with the original test APK."""
import re,subprocess,time,xml.etree.ElementTree as ET
from pathlib import Path

out=Path('evidence')
out.mkdir(exist_ok=True)
pkg='dev.buildlens.offline.test030'
def adb(*args):
    return subprocess.check_output(['adb',*map(str,args)],timeout=30)
def shell(*args):
    return adb('shell',*args).decode().strip()
def screenshot(name):
    (out/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
def launch():
    shell('am','start','-W','-n',pkg+'/dev.buildlens.offline.MainActivity')
def ui():
    shell('uiautomator','dump','/sdcard/test-ui.xml')
    raw=adb('exec-out','cat','/sdcard/test-ui.xml')
    (out/'last.xml').write_bytes(raw)
    return [x.attrib for x in ET.fromstring(raw).iter('node')]
def find(s):
    for _ in range(5):
        nodes=ui()
        for n in nodes:
            if s in n.get('text',''): return n
        time.sleep(.6)
    raise AssertionError((s,[n.get('text') for n in nodes if n.get('text')]))
def tap(s):
    x,y,r,b=map(int,re.findall(r'\d+',find(s)['bounds']))
    shell('input','tap',(x+r)//2,(y+b)//2)
def cancel(label):
    tap(label)
    time.sleep(1)
    assert any('documentsui' in n.get('package','') for n in ui()),'Picker not in foreground'
    for _ in range(4):
        shell('input','keyevent',4)
        if any(n.get('package')==pkg for n in ui()):break
    find('No rule matched')
    find('BUILD SUCCESSFUL · line 2')
    print('PASS cancel',label,'retained previous result')
def test():
    launch()
    find('Gradle launcher missing')
    tap('Hindi advice')
    find('प्रोजेक्ट का मुख्य')
    screenshot('01-hindi')
    print('PASS Hindi advice')
    tap('Clear')
    shell('input','text','Starting%sbuild')
    shell('input','keyevent',66)
    shell('input','text','BUILD%sSUCCESSFUL%sin%s8s')
    tap('Analyze log')
    find('BUILD SUCCESSFUL · line 2')
    find('No rule matched')
    screenshot('02-success')
    print('PASS successful build and zero matches')
    shell('settings','put','system','user_rotation',1)
    time.sleep(2)
    screenshot('03-landscape')
    w,h=__import__('struct').unpack('>II',(out/'03-landscape.png').read_bytes()[16:24])
    assert w>h
    shell('settings','put','system','user_rotation',0)
    time.sleep(2)
    find('BUILD SUCCESSFUL · line 2')
    assert find('Hindi advice')['checked']=='true'
    screenshot('04-return')
    print('PASS rotation and result retention')
    cancel('Open file')
    cancel('Save report')
    screenshot('05-cancel')
    shell('am','force-stop',pkg)
    launch()
    assert find('Hindi advice')['checked']=='true'
    find('प्रोजेक्ट का मुख्य')
    screenshot('06-relaunch')
    print('PASS Hindi preference across process restart')
try:
    test()
except Exception:
    screenshot('failure')
    print(shell('dumpsys','window','windows').split('mCurrentFocus=')[-1][:120])
    print(shell('logcat','-b','crash','-d')[-1500:])
    raise
